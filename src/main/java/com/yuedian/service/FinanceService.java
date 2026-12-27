package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuedian.common.AppUtil;
import com.yuedian.common.BizException;
import com.yuedian.dto.Requests;
import com.yuedian.entity.AppUser;
import com.yuedian.entity.BizOrder;
import com.yuedian.entity.Merchant;
import com.yuedian.entity.OrderSettlement;
import com.yuedian.entity.PlatformAccount;
import com.yuedian.entity.PlatformConfig;
import com.yuedian.entity.PlatformTransaction;
import com.yuedian.entity.Rider;
import com.yuedian.entity.WalletAccount;
import com.yuedian.entity.WalletTransaction;
import com.yuedian.entity.WithdrawRequest;
import com.yuedian.mapper.AppUserMapper;
import com.yuedian.mapper.MerchantMapper;
import com.yuedian.mapper.OrderSettlementMapper;
import com.yuedian.mapper.PlatformAccountMapper;
import com.yuedian.mapper.PlatformConfigMapper;
import com.yuedian.mapper.PlatformTransactionMapper;
import com.yuedian.mapper.RiderMapper;
import com.yuedian.mapper.WalletAccountMapper;
import com.yuedian.mapper.WalletTransactionMapper;
import com.yuedian.mapper.WithdrawRequestMapper;
import com.yuedian.security.Role;
import com.yuedian.security.UserContext;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class FinanceService {

    private static final BigDecimal DEFAULT_COMMISSION_RATE = new BigDecimal("10.00");

    private final PlatformConfigMapper configMapper;
    private final PlatformAccountMapper platformAccountMapper;
    private final PlatformTransactionMapper platformTransactionMapper;
    private final WalletAccountMapper walletAccountMapper;
    private final WalletTransactionMapper walletTransactionMapper;
    private final WithdrawRequestMapper withdrawRequestMapper;
    private final OrderSettlementMapper settlementMapper;
    private final MerchantMapper merchantMapper;
    private final RiderMapper riderMapper;
    private final AppUserMapper userMapper;

    public BigDecimal commissionRate() {
        return ensureConfig().getCommissionRate();
    }

    @Transactional
    public BigDecimal updateCommissionRate(BigDecimal rate) {
        PlatformConfig config = ensureConfig();
        config.setCommissionRate(rate.setScale(2, RoundingMode.HALF_UP));
        configMapper.updateById(config);
        return config.getCommissionRate();
    }

    /**
     * 用户支付成功后，钱先进入平台账户；此时还不是商户/骑手可提现余额。
     */
    @Transactional
    public void recordOrderPaid(BizOrder order) {
        BigDecimal amount = AppUtil.money(order.getPayAmount());
        if (order == null || amount.signum() <= 0) {
            return;
        }
        ensurePlatformAccount();
        platformAccountMapper.update(null, Wrappers.<PlatformAccount>lambdaUpdate()
                .eq(PlatformAccount::getId, 1L)
                .setSql("balance = balance + " + amount.toPlainString())
                .setSql("escrow_balance = escrow_balance + " + amount.toPlainString()));
        PlatformAccount account = platformAccount();
        platformLog("ORDER_PAY", amount, account, order.getOrderNo(), "用户支付，资金进入平台待结算账户");
    }

    /**
     * 商家拒单等场景：已支付订单取消，平台资金退回。
     */
    @Transactional
    public void recordOrderRefund(BizOrder order, String reason) {
        BigDecimal amount = AppUtil.money(order.getPayAmount());
        if (amount.signum() <= 0) {
            return;
        }
        ensurePlatformAccount();
        platformAccountMapper.update(null, Wrappers.<PlatformAccount>lambdaUpdate()
                .eq(PlatformAccount::getId, 1L)
                .setSql("balance = balance - " + amount.toPlainString())
                .setSql("escrow_balance = escrow_balance - " + amount.toPlainString()));
        PlatformAccount account = platformAccount();
        platformLog("ORDER_REFUND", amount.negate(), account, order.getOrderNo(),
                StringUtils.hasText(reason) ? reason : "订单退款");
    }

    /**
     * 订单完成结算：平台扣抽成，商户和骑手分别入账可提现钱包。
     * 优惠券由商户承担；骑手拿配送费；平台抽佣基数为商户商品+打包费-优惠券。
     */
    @Transactional
    public OrderSettlement settleOrder(BizOrder order) {
        OrderSettlement existing = settlementMapper.selectOne(Wrappers.<OrderSettlement>lambdaQuery()
                .eq(OrderSettlement::getOrderId, order.getId()).last("limit 1"));
        if (existing != null) {
            return existing;
        }

        BigDecimal product = AppUtil.money(order.getProductAmount());
        BigDecimal packing = AppUtil.money(order.getPackingFee());
        BigDecimal delivery = AppUtil.money(order.getDeliveryFee());
        BigDecimal coupon = AppUtil.money(order.getCouponAmount());
        BigDecimal pay = AppUtil.money(order.getPayAmount());
        BigDecimal rate = commissionRate();

        BigDecimal commissionBase = AppUtil.maxZero(product.add(packing).subtract(coupon));
        BigDecimal commission = AppUtil.money(commissionBase.multiply(rate)
                .divide(new BigDecimal("100"), 8, RoundingMode.HALF_UP));
        if (commission.compareTo(pay) > 0) {
            commission = pay;
        }
        BigDecimal remaining = AppUtil.money(pay.subtract(commission));
        BigDecimal riderIncome = order.getRiderId() == null
                ? BigDecimal.ZERO.setScale(2)
                : AppUtil.money(delivery.min(remaining));
        BigDecimal merchantIncome = AppUtil.money(remaining.subtract(riderIncome));

        Merchant merchant = merchantMapper.selectById(order.getMerchantId());
        if (merchant == null) {
            throw new BizException("订单所属商家不存在，无法结算");
        }
        Rider rider = order.getRiderId() == null ? null : riderMapper.selectById(order.getRiderId());

        // 平台待结算资金减少，抽成收入增加。
        ensurePlatformAccount();
        platformAccountMapper.update(null, Wrappers.<PlatformAccount>lambdaUpdate()
                .eq(PlatformAccount::getId, 1L)
                .setSql("escrow_balance = escrow_balance - " + pay.toPlainString())
                .setSql("commission_income = commission_income + " + commission.toPlainString()));
        PlatformAccount platform = platformAccount();
        platformLog("ORDER_SETTLE", commission, platform, order.getOrderNo(),
                "订单完成，平台抽成 " + commission.toPlainString());

        if (merchantIncome.signum() > 0) {
            creditWallet(merchant.getAccountId(), "MERCHANT", merchantIncome, order.getId(),
                    order.getOrderNo(), "ORDER_INCOME", "订单结算收入");
        }
        if (rider != null && riderIncome.signum() > 0) {
            creditWallet(rider.getAccountId(), "RIDER", riderIncome, order.getId(),
                    order.getOrderNo(), "ORDER_INCOME", "订单配送收入");
        }

        OrderSettlement settlement = new OrderSettlement();
        settlement.setOrderId(order.getId());
        settlement.setOrderNo(order.getOrderNo());
        settlement.setMerchantId(order.getMerchantId());
        settlement.setRiderId(order.getRiderId());
        settlement.setProductAmount(product);
        settlement.setPackingFee(packing);
        settlement.setDeliveryFee(delivery);
        settlement.setCouponAmount(coupon);
        settlement.setCommissionRate(rate);
        settlement.setCommissionBase(commissionBase);
        settlement.setPlatformCommission(commission);
        settlement.setMerchantIncome(merchantIncome);
        settlement.setRiderIncome(riderIncome);
        settlementMapper.insert(settlement);
        return settlement;
    }

    /**
     * 管理员取消已完成订单时，撤销原结算：扣回商户/骑手收入，冲减平台抽成并退款。
     */
    @Transactional
    public void reverseSettlement(BizOrder order, String reason) {
        OrderSettlement settlement = settlementMapper.selectOne(Wrappers.<OrderSettlement>lambdaQuery()
                .eq(OrderSettlement::getOrderId, order.getId()).last("limit 1"));
        if (settlement == null) {
            return;
        }
        Merchant merchant = merchantMapper.selectById(order.getMerchantId());
        Rider rider = order.getRiderId() == null ? null : riderMapper.selectById(order.getRiderId());
        BigDecimal merchantIncome = AppUtil.money(settlement.getMerchantIncome());
        BigDecimal riderIncome = AppUtil.money(settlement.getRiderIncome());
        BigDecimal commission = AppUtil.money(settlement.getPlatformCommission());
        BigDecimal pay = AppUtil.money(order.getPayAmount());

        if (merchant == null) {
            throw new BizException("商家不存在，无法撤销结算");
        }
        WalletAccount merchantWallet = walletAccountMapper.selectOne(Wrappers.<WalletAccount>lambdaQuery()
                .eq(WalletAccount::getAccountId, merchant.getAccountId())
                .eq(WalletAccount::getRole, "MERCHANT").last("limit 1"));
        if (merchantWallet == null || merchantWallet.getBalance().compareTo(merchantIncome) < 0) {
            throw new BizException("商户可提现余额不足，无法撤回该订单结算");
        }
        PlatformAccount platform = platformAccount();
        if (platform.getBalance().compareTo(pay) < 0 || platform.getCommissionIncome().compareTo(commission) < 0) {
            throw new BizException("平台资金不足，无法退款");
        }
        if (riderIncome.signum() > 0) {
            WalletAccount riderWallet = rider == null ? null
                    : walletAccountMapper.selectOne(Wrappers.<WalletAccount>lambdaQuery()
                    .eq(WalletAccount::getAccountId, rider.getAccountId())
                    .eq(WalletAccount::getRole, "RIDER").last("limit 1"));
            if (riderWallet == null || riderWallet.getBalance().compareTo(riderIncome) < 0) {
                throw new BizException("骑手可提现余额不足，无法撤回该订单结算");
            }
            walletAccountMapper.update(null, Wrappers.<WalletAccount>lambdaUpdate()
                    .eq(WalletAccount::getId, riderWallet.getId())
                    .ge(WalletAccount::getBalance, riderIncome)
                    .setSql("balance = balance - " + riderIncome.toPlainString())
                    .setSql("total_income = total_income - " + riderIncome.toPlainString()));
            WalletAccount after = walletAccountMapper.selectById(riderWallet.getId());
            walletLog(after, "RIDER", riderIncome.negate(), "ORDER_REVERSAL", order.getId(),
                    order.getOrderNo(), "管理员取消订单，撤回配送收入");
        }
        walletAccountMapper.update(null, Wrappers.<WalletAccount>lambdaUpdate()
                .eq(WalletAccount::getId, merchantWallet.getId())
                .ge(WalletAccount::getBalance, merchantIncome)
                .setSql("balance = balance - " + merchantIncome.toPlainString())
                .setSql("total_income = total_income - " + merchantIncome.toPlainString()));
        WalletAccount merchantAfter = walletAccountMapper.selectById(merchantWallet.getId());
        walletLog(merchantAfter, "MERCHANT", merchantIncome.negate(), "ORDER_REVERSAL", order.getId(),
                order.getOrderNo(), "管理员取消订单，撤回商户收入");

        platformAccountMapper.update(null, Wrappers.<PlatformAccount>lambdaUpdate()
                .eq(PlatformAccount::getId, 1L)
                .ge(PlatformAccount::getBalance, pay)
                .setSql("balance = balance - " + pay.toPlainString())
                .setSql("commission_income = commission_income - " + commission.toPlainString()));
        PlatformAccount platformAfter = platformAccount();
        platformLog("ORDER_REVERSAL", pay.negate(), platformAfter, order.getOrderNo(),
                StringUtils.hasText(reason) ? reason : "管理员取消订单并退款");
        settlementMapper.deleteById(settlement.getId());
    }

    public Views.WalletSummary currentWallet() {
        Role role = UserContext.required().role();
        WalletAccount wallet = getOrCreateWallet(UserContext.userId(), role.name());
        List<Views.WalletTransactionView> records = walletTransactionMapper.selectList(
                        Wrappers.<WalletTransaction>lambdaQuery()
                                .eq(WalletTransaction::getWalletId, wallet.getId())
                                .orderByDesc(WalletTransaction::getCreatedAt)
                                .last("limit 100"))
                .stream().map(tx -> new Views.WalletTransactionView(tx.getId(), tx.getType(), tx.getAmount(),
                        tx.getBalanceAfter(), tx.getOrderId(), tx.getOrderNo(), tx.getRemark(), tx.getCreatedAt()))
                .toList();
        return new Views.WalletSummary(wallet.getBalance(), wallet.getFrozenBalance(),
                wallet.getTotalIncome(), wallet.getTotalWithdrawn(), records);
    }

    @Transactional
    public Views.WithdrawRequestView createWithdrawal(Requests.WithdrawCreate request) {
        Role role = UserContext.required().role();
        if (role != Role.MERCHANT && role != Role.RIDER) {
            throw BizException.forbidden("只有商家和骑手可以申请提现");
        }
        BigDecimal amount = AppUtil.money(request.amount());
        if (amount.signum() <= 0) {
            throw new BizException("提现金额必须大于 0");
        }
        WalletAccount wallet = getOrCreateWallet(UserContext.userId(), role.name());
        int updated = walletAccountMapper.update(null, Wrappers.<WalletAccount>lambdaUpdate()
                .eq(WalletAccount::getId, wallet.getId())
                .ge(WalletAccount::getBalance, amount)
                .setSql("balance = balance - " + amount.toPlainString())
                .setSql("frozen_balance = frozen_balance + " + amount.toPlainString()));
        if (updated == 0) {
            throw new BizException("可提现余额不足");
        }
        WalletAccount after = walletAccountMapper.selectById(wallet.getId());

        WithdrawRequest withdrawal = new WithdrawRequest();
        withdrawal.setAccountId(UserContext.userId());
        withdrawal.setRole(role.name());
        withdrawal.setAmount(amount);
        withdrawal.setAccountName(request.accountName().trim());
        withdrawal.setAccountNo(request.accountNo().trim());
        withdrawal.setBankName(request.bankName() == null ? "" : request.bankName().trim());
        withdrawal.setStatus("PENDING");
        withdrawRequestMapper.insert(withdrawal);

        walletLog(after, role.name(), amount.negate(), "WITHDRAW_FREEZE",
                null, "提现申请，余额冻结");
        return toWithdrawView(withdrawal);
    }

    public List<Views.WithdrawRequestView> currentWithdrawals() {
        Role role = UserContext.required().role();
        return withdrawRequestMapper.selectList(Wrappers.<WithdrawRequest>lambdaQuery()
                        .eq(WithdrawRequest::getAccountId, UserContext.userId())
                        .eq(WithdrawRequest::getRole, role.name())
                        .orderByDesc(WithdrawRequest::getCreatedAt))
                .stream().map(this::toWithdrawView).toList();
    }

    public List<Views.OrderSettlementView> settlements() {
        return settlementMapper.selectList(Wrappers.<OrderSettlement>lambdaQuery()
                        .orderByDesc(OrderSettlement::getCreatedAt)
                        .last("limit 200"))
                .stream().map(this::toSettlementView).toList();
    }

    public List<Views.WithdrawRequestView> withdrawals(String status) {
        return withdrawRequestMapper.selectList(Wrappers.<WithdrawRequest>lambdaQuery()
                        .eq(StringUtils.hasText(status), WithdrawRequest::getStatus,
                                status == null ? "" : status.toUpperCase())
                        .orderByDesc(WithdrawRequest::getCreatedAt))
                .stream().map(this::toWithdrawView).toList();
    }

    @Transactional
    public List<Views.WithdrawRequestView> batchApproveWithdrawals(Requests.BatchWithdrawApprove request) {
        List<Long> ids = request.ids() == null ? List.of() : request.ids().stream().distinct().toList();
        if (ids.isEmpty()) {
            throw new BizException("请勾选要打款的提现申请");
        }
        for (Long id : ids) {
            reviewWithdrawal(id, new Requests.WithdrawalReview(true, "批量审核通过"));
        }
        return ids.stream().map(withdrawRequestMapper::selectById).map(this::toWithdrawView).toList();
    }

    public byte[] exportWithdrawalsCsv(String status) {
        List<Views.WithdrawRequestView> list = withdrawals(status);
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("ID,申请时间,身份,申请人,金额,收款人,收款账号,开户行,状态,拒绝原因,审核时间,打款时间\r\n");
        for (Views.WithdrawRequestView item : list) {
            csv.append(csv(item.id())).append(',')
                    .append(csv(item.createdAt() == null ? "" : item.createdAt().format(formatter))).append(',')
                    .append(csv(roleLabel(item.role()))).append(',')
                    .append(csv(item.applicantName())).append(',')
                    .append(csv(item.amount())).append(',')
                    .append(csv(item.accountName())).append(',')
                    .append(csv(item.accountNo())).append(',')
                    .append(csv(item.bankName())).append(',')
                    .append(csv(withdrawStatusLabel(item.status()))).append(',')
                    .append(csv(item.rejectReason())).append(',')
                    .append(csv(item.reviewedAt() == null ? "" : item.reviewedAt().format(formatter))).append(',')
                    .append(csv(item.paidAt() == null ? "" : item.paidAt().format(formatter))).append("\r\n");
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String csv(Object value) {
        String text = value == null ? "" : String.valueOf(value);
        return "\"" + text.replace("\"", "\"\"") + "\"";
    }

    private String roleLabel(String role) {
        return "MERCHANT".equals(role) ? "商户" : "RIDER".equals(role) ? "骑手" : role;
    }

    private String withdrawStatusLabel(String status) {
        return "PENDING".equals(status) ? "待审核" : "PAID".equals(status) ? "已打款"
                : "REJECTED".equals(status) ? "已拒绝" : status;
    }

    @Transactional
    public Views.WithdrawRequestView reviewWithdrawal(Long id, Requests.WithdrawalReview request) {
        WithdrawRequest withdrawal = withdrawRequestMapper.selectById(id);
        if (withdrawal == null) {
            throw BizException.notFound("提现申请不存在");
        }
        if (!"PENDING".equals(withdrawal.getStatus())) {
            throw new BizException("该提现申请已处理");
        }
        WalletAccount wallet = walletAccountMapper.selectOne(Wrappers.<WalletAccount>lambdaQuery()
                .eq(WalletAccount::getAccountId, withdrawal.getAccountId())
                .eq(WalletAccount::getRole, withdrawal.getRole()).last("limit 1"));
        if (wallet == null) {
            throw new BizException("提现账号钱包不存在");
        }
        BigDecimal amount = AppUtil.money(withdrawal.getAmount());
        if (Boolean.TRUE.equals(request.approved())) {
            ensurePlatformAccount();
            int platformUpdated = platformAccountMapper.update(null, Wrappers.<PlatformAccount>lambdaUpdate()
                    .eq(PlatformAccount::getId, 1L)
                    .ge(PlatformAccount::getBalance, amount)
                    .setSql("balance = balance - " + amount.toPlainString())
                    .setSql("withdrawn_total = withdrawn_total + " + amount.toPlainString()));
            if (platformUpdated == 0) {
                throw new BizException("平台可支付资金不足，无法打款");
            }
            int walletUpdated = walletAccountMapper.update(null, Wrappers.<WalletAccount>lambdaUpdate()
                    .eq(WalletAccount::getId, wallet.getId())
                    .ge(WalletAccount::getFrozenBalance, amount)
                    .setSql("frozen_balance = frozen_balance - " + amount.toPlainString())
                    .setSql("total_withdrawn = total_withdrawn + " + amount.toPlainString()));
            if (walletUpdated == 0) {
                throw new BizException("冻结余额不足，无法完成打款");
            }
            WalletAccount after = walletAccountMapper.selectById(wallet.getId());
            PlatformAccount platform = platformAccount();
            platformLog("WITHDRAW_PAYOUT", amount.negate(), platform, null, "提现打款给用户：" + withdrawal.getAccountName());
            walletLog(after, withdrawal.getRole(), amount.negate(), "WITHDRAW_PAID", null, "提现已打款");
            withdrawal.setStatus("PAID");
            withdrawal.setReviewedBy(UserContext.userId());
            withdrawal.setReviewedAt(LocalDateTime.now());
            withdrawal.setPaidAt(LocalDateTime.now());
        } else {
            if (!StringUtils.hasText(request.reason())) {
                throw new BizException("请填写拒绝原因");
            }
            int walletUpdated = walletAccountMapper.update(null, Wrappers.<WalletAccount>lambdaUpdate()
                    .eq(WalletAccount::getId, wallet.getId())
                    .ge(WalletAccount::getFrozenBalance, amount)
                    .setSql("frozen_balance = frozen_balance - " + amount.toPlainString())
                    .setSql("balance = balance + " + amount.toPlainString()));
            if (walletUpdated == 0) {
                throw new BizException("冻结余额不足，无法退回");
            }
            WalletAccount after = walletAccountMapper.selectById(wallet.getId());
            walletLog(after, withdrawal.getRole(), amount, "WITHDRAW_REFUND", null, "提现被拒绝，余额退回");
            withdrawal.setStatus("REJECTED");
            withdrawal.setRejectReason(request.reason().trim());
            withdrawal.setReviewedBy(UserContext.userId());
            withdrawal.setReviewedAt(LocalDateTime.now());
        }
        withdrawRequestMapper.updateById(withdrawal);
        return toWithdrawView(withdrawal);
    }

    public Map<String, Object> adminSummary() {
        PlatformAccount platform = platformAccount();
        List<WalletAccount> wallets = walletAccountMapper.selectList(Wrappers.<WalletAccount>lambdaQuery());
        BigDecimal merchantBalance = wallets.stream().filter(w -> "MERCHANT".equals(w.getRole()))
                .map(WalletAccount::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal riderBalance = wallets.stream().filter(w -> "RIDER".equals(w.getRole()))
                .map(WalletAccount::getBalance).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<WithdrawRequest> pending = withdrawRequestMapper.selectList(Wrappers.<WithdrawRequest>lambdaQuery()
                .eq(WithdrawRequest::getStatus, "PENDING"));
        BigDecimal pendingAmount = pending.stream().map(WithdrawRequest::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("commissionRate", commissionRate());
        Map<String, Object> account = new LinkedHashMap<>();
        account.put("balance", platform.getBalance());
        account.put("escrowBalance", platform.getEscrowBalance());
        account.put("commissionIncome", platform.getCommissionIncome());
        account.put("withdrawnTotal", platform.getWithdrawnTotal());
        result.put("platform", account);
        result.put("merchantWalletTotal", AppUtil.money(merchantBalance));
        result.put("riderWalletTotal", AppUtil.money(riderBalance));
        result.put("pendingWithdrawCount", pending.size());
        result.put("pendingWithdrawAmount", AppUtil.money(pendingAmount));
        result.put("recentSettlements", settlementMapper.selectList(Wrappers.<OrderSettlement>lambdaQuery()
                        .orderByDesc(OrderSettlement::getCreatedAt).last("limit 20"))
                .stream().map(this::toSettlementView).toList());
        result.put("recentWithdrawals", withdrawRequestMapper.selectList(Wrappers.<WithdrawRequest>lambdaQuery()
                        .orderByDesc(WithdrawRequest::getCreatedAt).last("limit 20"))
                .stream().map(this::toWithdrawView).toList());
        return result;
    }

    private WalletAccount getOrCreateWallet(Long accountId, String role) {
        WalletAccount wallet = walletAccountMapper.selectOne(Wrappers.<WalletAccount>lambdaQuery()
                .eq(WalletAccount::getAccountId, accountId).eq(WalletAccount::getRole, role).last("limit 1"));
        if (wallet != null) {
            return wallet;
        }
        WalletAccount created = new WalletAccount();
        created.setAccountId(accountId);
        created.setRole(role);
        created.setBalance(BigDecimal.ZERO.setScale(2));
        created.setFrozenBalance(BigDecimal.ZERO.setScale(2));
        created.setTotalIncome(BigDecimal.ZERO.setScale(2));
        created.setTotalWithdrawn(BigDecimal.ZERO.setScale(2));
        walletAccountMapper.insert(created);
        return created;
    }

    private void creditWallet(Long accountId, String role, BigDecimal amount, Long orderId,
                              String orderNo, String type, String remark) {
        WalletAccount wallet = getOrCreateWallet(accountId, role);
        walletAccountMapper.update(null, Wrappers.<WalletAccount>lambdaUpdate()
                .eq(WalletAccount::getId, wallet.getId())
                .setSql("balance = balance + " + amount.toPlainString())
                .setSql("total_income = total_income + " + amount.toPlainString()));
        WalletAccount after = walletAccountMapper.selectById(wallet.getId());
        walletLog(after, role, amount, type, orderId, orderNo, remark);
    }

    private void walletLog(WalletAccount wallet, String role, BigDecimal amount, String type,
                           Long orderId, String remark) {
        walletLog(wallet, role, amount, type, orderId, null, remark);
    }

    private void walletLog(WalletAccount wallet, String role, BigDecimal amount, String type,
                           Long orderId, String orderNo, String remark) {
        WalletTransaction tx = new WalletTransaction();
        tx.setWalletId(wallet.getId());
        tx.setAccountId(wallet.getAccountId());
        tx.setRole(role);
        tx.setOrderId(orderId);
        tx.setOrderNo(orderNo);
        tx.setType(type);
        tx.setAmount(AppUtil.money(amount));
        tx.setBalanceAfter(AppUtil.money(wallet.getBalance()));
        tx.setRemark(remark);
        walletTransactionMapper.insert(tx);
    }

    private void platformLog(String type, BigDecimal amount, PlatformAccount account,
                             String orderNo, String remark) {
        PlatformTransaction tx = new PlatformTransaction();
        tx.setType(type);
        tx.setAmount(AppUtil.money(amount));
        tx.setBalanceAfter(account.getBalance());
        tx.setEscrowAfter(account.getEscrowBalance());
        tx.setOrderNo(orderNo);
        tx.setRemark(remark);
        platformTransactionMapper.insert(tx);
    }

    private PlatformAccount platformAccount() {
        ensurePlatformAccount();
        return platformAccountMapper.selectById(1L);
    }

    private void ensurePlatformAccount() {
        if (platformAccountMapper.selectById(1L) != null) {
            return;
        }
        PlatformAccount account = new PlatformAccount();
        account.setId(1L);
        account.setBalance(BigDecimal.ZERO.setScale(2));
        account.setEscrowBalance(BigDecimal.ZERO.setScale(2));
        account.setCommissionIncome(BigDecimal.ZERO.setScale(2));
        account.setWithdrawnTotal(BigDecimal.ZERO.setScale(2));
        platformAccountMapper.insert(account);
    }

    private PlatformConfig ensureConfig() {
        PlatformConfig config = configMapper.selectById(1L);
        if (config != null) {
            return config;
        }
        config = new PlatformConfig();
        config.setId(1L);
        config.setCommissionRate(DEFAULT_COMMISSION_RATE);
        configMapper.insert(config);
        return config;
    }

    private Views.WithdrawRequestView toWithdrawView(WithdrawRequest withdrawal) {
        AppUser user = userMapper.selectById(withdrawal.getAccountId());
        String name = user == null ? "" : (StringUtils.hasText(user.getNickname())
                ? user.getNickname() : user.getUsername());
        return new Views.WithdrawRequestView(withdrawal.getId(), withdrawal.getAccountId(), withdrawal.getRole(),
                withdrawal.getAmount(), withdrawal.getAccountName(), withdrawal.getAccountNo(),
                withdrawal.getBankName(), withdrawal.getStatus(), withdrawal.getRejectReason(), name,
                withdrawal.getCreatedAt(), withdrawal.getReviewedAt(), withdrawal.getPaidAt());
    }

    private Views.OrderSettlementView toSettlementView(OrderSettlement settlement) {
        return new Views.OrderSettlementView(settlement.getId(), settlement.getOrderId(), settlement.getOrderNo(),
                settlement.getMerchantId(), settlement.getRiderId(), settlement.getProductAmount(),
                settlement.getPackingFee(), settlement.getDeliveryFee(), settlement.getCouponAmount(),
                settlement.getCommissionRate(), settlement.getCommissionBase(), settlement.getPlatformCommission(),
                settlement.getMerchantIncome(), settlement.getRiderIncome(), settlement.getCreatedAt());
    }
}

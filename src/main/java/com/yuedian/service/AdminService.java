package com.yuedian.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuedian.common.AppUtil;
import com.yuedian.common.BizException;
import com.yuedian.common.BizStatus;
import com.yuedian.common.OrderStatus;
import com.yuedian.common.PageResult;
import com.yuedian.dto.Requests;
import com.yuedian.entity.AppUser;
import com.yuedian.entity.BizOrder;
import com.yuedian.entity.CartItem;
import com.yuedian.entity.Coupon;
import com.yuedian.entity.Merchant;
import com.yuedian.entity.MerchantAuditLog;
import com.yuedian.entity.Product;
import com.yuedian.entity.Rider;
import com.yuedian.entity.UserAddress;
import com.yuedian.entity.UserCoupon;
import com.yuedian.mapper.AppUserMapper;
import com.yuedian.mapper.BizOrderMapper;
import com.yuedian.mapper.CartItemMapper;
import com.yuedian.mapper.CouponMapper;
import com.yuedian.mapper.MerchantAuditLogMapper;
import com.yuedian.mapper.MerchantCategoryMapper;
import com.yuedian.mapper.MerchantMapper;
import com.yuedian.mapper.ProductMapper;
import com.yuedian.mapper.RiderMapper;
import com.yuedian.mapper.UserAddressMapper;
import com.yuedian.mapper.UserCouponMapper;
import com.yuedian.security.UserContext;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AdminService {

    private final AppUserMapper userMapper;
    private final MerchantMapper merchantMapper;
    private final MerchantCategoryMapper categoryMapper;
    private final ProductMapper productMapper;
    private final RiderMapper riderMapper;
    private final BizOrderMapper orderMapper;
    private final CouponMapper couponMapper;
    private final CartItemMapper cartItemMapper;
    private final UserAddressMapper userAddressMapper;
    private final UserCouponMapper userCouponMapper;
    private final MerchantAuditLogMapper auditLogMapper;
    private final OrderService orderService;
    private final PublicService publicService;
    private final PasswordEncoder passwordEncoder;

    public Map<String, Object> dashboard() {
        LocalDateTime today = LocalDate.now().atStartOfDay();
        long userCount = userMapper.selectCount(Wrappers.<AppUser>lambdaQuery().eq(AppUser::getRole, "USER"));
        long merchantCount = merchantMapper.selectCount(Wrappers.<Merchant>lambdaQuery());
        long approvedMerchants = merchantMapper.selectCount(Wrappers.<Merchant>lambdaQuery()
                .eq(Merchant::getStatus, BizStatus.APPROVED));
        long pendingMerchants = merchantMapper.selectCount(Wrappers.<Merchant>lambdaQuery()
                .eq(Merchant::getStatus, BizStatus.PENDING));
        long riderCount = riderMapper.selectCount(Wrappers.<Rider>lambdaQuery());
        long pendingRiders = riderMapper.selectCount(Wrappers.<Rider>lambdaQuery()
                .eq(Rider::getStatus, BizStatus.PENDING));
        long productCount = productMapper.selectCount(Wrappers.<Product>lambdaQuery());
        List<BizOrder> todayOrders = orderMapper.selectList(Wrappers.<BizOrder>lambdaQuery()
                .ge(BizOrder::getCreatedAt, today));
        BigDecimal gmv = todayOrders.stream()
                .filter(o -> !OrderStatus.CANCELLED.equals(o.getStatus())
                        && !OrderStatus.PENDING_PAYMENT.equals(o.getStatus()))
                .map(BizOrder::getPayAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("userCount", userCount);
        stats.put("merchantCount", merchantCount);
        stats.put("approvedMerchants", approvedMerchants);
        stats.put("pendingMerchants", pendingMerchants);
        stats.put("riderCount", riderCount);
        stats.put("pendingRiders", pendingRiders);
        stats.put("productCount", productCount);
        stats.put("todayOrders", todayOrders.size());
        stats.put("todayGmv", AppUtil.money(gmv));
        stats.put("totalGmv", AppUtil.money(orderMapper.selectList(Wrappers.<BizOrder>lambdaQuery()
                        .ne(BizOrder::getStatus, OrderStatus.PENDING_PAYMENT)
                        .ne(BizOrder::getStatus, OrderStatus.CANCELLED))
                .stream().map(BizOrder::getPayAmount).reduce(BigDecimal.ZERO, BigDecimal::add)));

        List<Map<String, Object>> trend = new ArrayList<>();
        for (int i = 6; i >= 0; i--) {
            LocalDate day = LocalDate.now().minusDays(i);
            LocalDateTime start = day.atStartOfDay();
            LocalDateTime end = day.plusDays(1).atStartOfDay();
            List<BizOrder> orders = orderMapper.selectList(Wrappers.<BizOrder>lambdaQuery()
                    .ge(BizOrder::getCreatedAt, start)
                    .lt(BizOrder::getCreatedAt, end));
            BigDecimal amount = orders.stream()
                    .filter(o -> !OrderStatus.CANCELLED.equals(o.getStatus())
                            && !OrderStatus.PENDING_PAYMENT.equals(o.getStatus()))
                    .map(BizOrder::getPayAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("date", day.toString().substring(5));
            point.put("orders", orders.size());
            point.put("amount", AppUtil.money(amount));
            trend.add(point);
        }
        stats.put("trend", trend);
        stats.put("recentOrders", orderMapper.selectList(Wrappers.<BizOrder>lambdaQuery()
                        .orderByDesc(BizOrder::getCreatedAt).last("limit 6"))
                .stream().map(orderService::toView).toList());
        stats.put("pendingMerchantList", merchantMapper.selectList(Wrappers.<Merchant>lambdaQuery()
                        .eq(Merchant::getStatus, BizStatus.PENDING)
                        .orderByAsc(Merchant::getCreatedAt)
                        .last("limit 5"))
                .stream().map(Views.MerchantCard::from).toList());
        return stats;
    }

    public PageResult<Views.AdminMerchant> merchants(String status, String keyword, long page, long size) {
        LambdaQueryWrapper<Merchant> query = Wrappers.<Merchant>lambdaQuery()
                .orderByDesc(Merchant::getCreatedAt);
        if (StringUtils.hasText(status)) {
            query.eq(Merchant::getStatus, status.toUpperCase());
        }
        if (StringUtils.hasText(keyword)) {
            query.like(Merchant::getShopName, keyword.trim());
        }
        IPage<Merchant> result = merchantMapper.selectPage(new Page<>(page, size), query);
        List<Views.AdminMerchant> list = result.getRecords().stream().map(m -> {
            AppUser account = userMapper.selectById(m.getAccountId());
            long products = productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                    .eq(Product::getMerchantId, m.getId()));
            return new Views.AdminMerchant(m, account == null ? "" : account.getUsername(),
                    account == null ? "" : account.getStatus(), products, m.getAccountId());
        }).toList();
        return PageResult.of(list, result.getTotal(), page, size);
    }

    public Views.AdminMerchant merchant(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw BizException.notFound("商家不存在");
        }
        AppUser account = userMapper.selectById(merchant.getAccountId());
        long products = productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .eq(Product::getMerchantId, merchantId));
        return new Views.AdminMerchant(merchant, account == null ? "" : account.getUsername(),
                account == null ? "" : account.getStatus(), products, merchant.getAccountId());
    }

    @Transactional
    public Views.AdminMerchant auditMerchant(Long merchantId, Requests.Audit request) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw BizException.notFound("商家不存在");
        }
        if (BizStatus.APPROVED.equals(merchant.getStatus())) {
            throw new BizException("该商家已通过审核");
        }
        if (Boolean.TRUE.equals(request.approved())) {
            if (!StringUtils.hasText(merchant.getLogo()) || !StringUtils.hasText(merchant.getCover())
                    || !StringUtils.hasText(merchant.getAddress())) {
                throw new BizException("商家资料不完整，不能通过审核");
            }
            merchant.setStatus(BizStatus.APPROVED);
            merchant.setRejectReason(null);
        } else {
            if (!StringUtils.hasText(request.reason())) {
                throw new BizException("请填写驳回原因");
            }
            merchant.setStatus(BizStatus.REJECTED);
            merchant.setRejectReason(request.reason());
        }
        merchantMapper.updateById(merchant);
        MerchantAuditLog log = new MerchantAuditLog();
        log.setMerchantId(merchantId);
        log.setAdminId(UserContext.userId());
        log.setAction(Boolean.TRUE.equals(request.approved()) ? "APPROVED" : "REJECTED");
        log.setReason(request.reason());
        auditLogMapper.insert(log);
        return merchant(merchantId);
    }

    public Merchant updateMerchantStatus(Long merchantId, String status) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw BizException.notFound("商家不存在");
        }
        String normalized = status == null ? "" : status.toUpperCase();
        if (!List.of(BizStatus.APPROVED, BizStatus.SUSPENDED).contains(normalized)) {
            throw new BizException("商家状态不正确");
        }
        merchant.setStatus(normalized);
        merchantMapper.updateById(merchant);
        return merchant;
    }

    public PageResult<Views.UserInfo> users(String keyword, String status, long page, long size) {
        LambdaQueryWrapper<AppUser> query = Wrappers.<AppUser>lambdaQuery()
                .eq(AppUser::getRole, "USER")
                .orderByDesc(AppUser::getCreatedAt);
        if (StringUtils.hasText(keyword)) {
            String key = keyword.trim();
            query.and(w -> w.like(AppUser::getNickname, key)
                    .or().like(AppUser::getUsername, key)
                    .or().like(AppUser::getPhone, key));
        }
        if (StringUtils.hasText(status)) {
            query.eq(AppUser::getStatus, status.toUpperCase());
        }
        IPage<AppUser> result = userMapper.selectPage(new Page<>(page, size), query);
        List<Views.UserInfo> list = result.getRecords().stream()
                .map(u -> new Views.UserInfo(u.getId(), u.getUsername(), u.getNickname(), u.getPhone(),
                        u.getAvatar(), u.getRole(), u.getStatus()))
                .toList();
        return PageResult.of(list, result.getTotal(), page, size);
    }

    public AppUser updateUserStatus(Long userId, String status) {
        AppUser user = userMapper.selectById(userId);
        if (user == null || !"USER".equals(user.getRole())) {
            throw BizException.notFound("用户不存在");
        }
        String normalized = status == null ? "" : status.toUpperCase();
        if (!List.of(BizStatus.ACTIVE, BizStatus.DISABLED).contains(normalized)) {
            throw new BizException("用户状态不正确");
        }
        user.setStatus(normalized);
        userMapper.updateById(user);
        return user;
    }

    @Transactional
    public void deleteUser(Long userId) {
        AppUser user = userMapper.selectById(userId);
        if (user == null || !"USER".equals(user.getRole())) {
            throw BizException.notFound("用户不存在");
        }
        long activeOrders = orderMapper.selectCount(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getUserId, userId)
                .in(BizOrder::getStatus, OrderStatus.PENDING_PAYMENT, OrderStatus.PAID,
                        OrderStatus.ACCEPTED, OrderStatus.PREPARING, OrderStatus.READY,
                        OrderStatus.DELIVERING));
        if (activeOrders > 0) {
            throw new BizException("该用户还有进行中的订单，暂不能删除");
        }
        cartItemMapper.delete(Wrappers.<CartItem>lambdaQuery().eq(CartItem::getUserId, userId));
        userAddressMapper.delete(Wrappers.<UserAddress>lambdaQuery().eq(UserAddress::getUserId, userId));
        userCouponMapper.delete(Wrappers.<UserCoupon>lambdaQuery().eq(UserCoupon::getUserId, userId));
        userMapper.deleteById(userId);
    }

    public PageResult<Views.AdminAccount> admins(String keyword, String status, long page, long size) {
        LambdaQueryWrapper<AppUser> query = Wrappers.<AppUser>lambdaQuery()
                .eq(AppUser::getRole, "ADMIN")
                .orderByAsc(AppUser::getId);
        if (StringUtils.hasText(keyword)) {
            String key = keyword.trim();
            query.and(w -> w.like(AppUser::getUsername, key)
                    .or().like(AppUser::getNickname, key)
                    .or().like(AppUser::getPhone, key));
        }
        if (StringUtils.hasText(status)) {
            query.eq(AppUser::getStatus, status.toUpperCase());
        }
        IPage<AppUser> result = userMapper.selectPage(new Page<>(page, size), query);
        return PageResult.of(result.getRecords().stream().map(this::toAdminAccount).toList(),
                result.getTotal(), page, size);
    }

    @Transactional
    public Views.AdminAccount createAdmin(Requests.AdminCreate request) {
        Long exists = userMapper.selectCount(Wrappers.<AppUser>lambdaQuery()
                .eq(AppUser::getUsername, request.username().trim())
                .eq(AppUser::getRole, "ADMIN"));
        if (exists > 0) {
            throw new BizException("管理员账号已存在");
        }
        AppUser user = new AppUser();
        user.setUsername(request.username().trim());
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole("ADMIN");
        user.setNickname(StringUtils.hasText(request.nickname()) ? request.nickname().trim() : "平台管理员");
        user.setPhone(request.phone());
        user.setStatus(BizStatus.ACTIVE);
        user.setTokenVersion(0);
        user.setSuperAdmin(0);
        userMapper.insert(user);
        return toAdminAccount(user);
    }

    public Views.AdminAccount updateAdmin(Long id, Requests.AdminUpdate request) {
        AppUser admin = requireAdmin(id);
        if (StringUtils.hasText(request.nickname())) {
            admin.setNickname(request.nickname().trim());
        }
        if (request.phone() != null) {
            admin.setPhone(request.phone().trim());
        }
        if (StringUtils.hasText(request.avatar())) {
            admin.setAvatar(request.avatar());
        }
        userMapper.updateById(admin);
        return toAdminAccount(admin);
    }

    @Transactional
    public Views.AdminAccount updateAdminStatus(Long id, String status) {
        AppUser admin = requireAdmin(id);
        String normalized = status == null ? "" : status.toUpperCase();
        if (!List.of(BizStatus.ACTIVE, BizStatus.DISABLED).contains(normalized)) {
            throw new BizException("管理员状态不正确");
        }
        if (BizStatus.DISABLED.equals(normalized)) {
            if (Objects.equals(id, UserContext.userId())) {
                throw new BizException("不能停用当前登录的管理员账号");
            }
            Long activeCount = userMapper.selectCount(Wrappers.<AppUser>lambdaQuery()
                    .eq(AppUser::getRole, "ADMIN")
                    .eq(AppUser::getStatus, BizStatus.ACTIVE));
            if (activeCount <= 1) {
                throw new BizException("至少需要保留一个启用状态的管理员");
            }
        }
        admin.setStatus(normalized);
        int version = admin.getTokenVersion() == null ? 0 : admin.getTokenVersion();
        admin.setTokenVersion(version + 1);
        userMapper.updateById(admin);
        return toAdminAccount(admin);
    }

    @Transactional
    public void resetAccountPassword(Long id, Requests.PasswordReset request) {
        AppUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.notFound("账号不存在");
        }
        user.setPassword(passwordEncoder.encode(request.newPassword()));
        int version = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        user.setTokenVersion(version + 1);
        userMapper.updateById(user);
    }

    public void resetAdminPassword(Long id, Requests.PasswordReset request) {
        AppUser admin = requireAdmin(id);
        admin.setPassword(passwordEncoder.encode(request.newPassword()));
        int version = admin.getTokenVersion() == null ? 0 : admin.getTokenVersion();
        admin.setTokenVersion(version + 1);
        userMapper.updateById(admin);
    }

    private AppUser requireAdmin(Long id) {
        AppUser user = userMapper.selectById(id);
        if (user == null || !"ADMIN".equals(user.getRole())) {
            throw BizException.notFound("管理员账号不存在");
        }
        return user;
    }

    private Views.AdminAccount toAdminAccount(AppUser user) {
        return new Views.AdminAccount(user.getId(), user.getUsername(), user.getNickname(),
                user.getPhone(), user.getAvatar(), user.getStatus(),
                user.getCreatedAt(), user.getLastLoginAt());
    }

    public PageResult<Views.AdminRider> riders(String status, String keyword, long page, long size) {
        LambdaQueryWrapper<Rider> query = Wrappers.<Rider>lambdaQuery().orderByDesc(Rider::getCreatedAt);
        if (StringUtils.hasText(status)) {
            query.eq(Rider::getStatus, status.toUpperCase());
        }
        if (StringUtils.hasText(keyword)) {
            query.and(w -> w.like(Rider::getName, keyword.trim())
                    .or().like(Rider::getPhone, keyword.trim()));
        }
        IPage<Rider> result = riderMapper.selectPage(new Page<>(page, size), query);
        List<Views.AdminRider> list = result.getRecords().stream().map(r -> {
            AppUser account = userMapper.selectById(r.getAccountId());
            return new Views.AdminRider(r, account == null ? "" : account.getUsername(),
                    account == null ? "" : account.getStatus(), r.getAccountId());
        }).toList();
        return PageResult.of(list, result.getTotal(), page, size);
    }

    @Transactional
    public Views.AdminRider auditRider(Long riderId, Requests.Audit request) {
        Rider rider = riderMapper.selectById(riderId);
        if (rider == null) {
            throw BizException.notFound("骑手不存在");
        }
        if (Boolean.TRUE.equals(request.approved())) {
            if (rider.getStatus() == null || !List.of(BizStatus.PENDING, BizStatus.REJECTED)
                    .contains(rider.getStatus())) {
                throw new BizException("当前骑手状态不可审核");
            }
            rider.setStatus(BizStatus.APPROVED);
            rider.setRejectReason(null);
        } else {
            if (!StringUtils.hasText(request.reason())) {
                throw new BizException("请填写驳回原因");
            }
            rider.setStatus(BizStatus.REJECTED);
            rider.setRejectReason(request.reason());
            rider.setOnline(0);
        }
        riderMapper.updateById(rider);
        return new Views.AdminRider(rider, "", "", rider.getAccountId());
    }

    public PageResult<Views.AdminProduct> products(String keyword, Long merchantId, long page, long size) {
        LambdaQueryWrapper<Product> query = Wrappers.<Product>lambdaQuery()
                .orderByDesc(Product::getCreatedAt);
        if (StringUtils.hasText(keyword)) {
            query.like(Product::getName, keyword.trim());
        }
        if (merchantId != null) {
            query.eq(Product::getMerchantId, merchantId);
        }
        IPage<Product> result = productMapper.selectPage(new Page<>(page, size), query);
        Map<Long, Merchant> merchants = new LinkedHashMap<>();
        Map<Long, String> categories = new LinkedHashMap<>();
        if (!result.getRecords().isEmpty()) {
            merchantMapper.selectBatchIds(result.getRecords().stream().map(Product::getMerchantId).distinct().toList())
                    .forEach(m -> merchants.put(m.getId(), m));
            categoryMapper.selectBatchIds(result.getRecords().stream().map(Product::getCategoryId)
                            .filter(Objects::nonNull).distinct().toList())
                    .forEach(c -> categories.put(c.getId(), c.getName()));
        }
        List<Views.AdminProduct> list = result.getRecords().stream()
                .map(p -> new Views.AdminProduct(p,
                        merchants.containsKey(p.getMerchantId()) ? merchants.get(p.getMerchantId()).getShopName() : "",
                        categories.getOrDefault(p.getCategoryId(), "")))
                .toList();
        return PageResult.of(list, result.getTotal(), page, size);
    }

    public Views.Order cancelOrder(String orderNo, Requests.CancelOrder request) {
        return orderService.adminCancel(orderNo, request.reason());
    }

    public PageResult<Views.Order> orders(String status, String keyword, long page, long size) {
        return orderService.adminOrders(status, keyword, page, size);
    }

    public List<Views.CouponInfo> coupons() {
        List<Coupon> coupons = couponMapper.selectList(Wrappers.<Coupon>lambdaQuery()
                .orderByDesc(Coupon::getCreatedAt).last("limit 100"));
        Map<Long, Merchant> merchants = publicService.merchantMap(coupons);
        return coupons.stream().map(c -> publicService.toCouponInfo(c,
                merchants.containsKey(c.getMerchantId()) ? merchants.get(c.getMerchantId()).getShopName() : "",
                false, null)).toList();
    }
}

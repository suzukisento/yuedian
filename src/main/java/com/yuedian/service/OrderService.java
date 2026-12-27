package com.yuedian.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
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
import com.yuedian.entity.OrderItem;
import com.yuedian.entity.OrderStatusLog;
import com.yuedian.entity.Product;
import com.yuedian.entity.Rider;
import com.yuedian.entity.UserAddress;
import com.yuedian.entity.UserCoupon;
import com.yuedian.mapper.AppUserMapper;
import com.yuedian.mapper.BizOrderMapper;
import com.yuedian.mapper.MerchantMapper;
import com.yuedian.mapper.OrderItemMapper;
import com.yuedian.mapper.OrderStatusLogMapper;
import com.yuedian.mapper.ProductMapper;
import com.yuedian.mapper.RiderMapper;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final BizOrderMapper orderMapper;
    private final AppUserMapper userMapper;
    private final OrderItemMapper orderItemMapper;
    private final OrderStatusLogMapper statusLogMapper;
    private final MerchantMapper merchantMapper;
    private final RiderMapper riderMapper;
    private final ProductMapper productMapper;
    private final CartService cartService;
    private final CouponService couponService;
    private final PublicService publicService;
    private final AddressService addressService;
    private final FinanceService financeService;
    private final ObjectMapper objectMapper;

    public Views.Preview preview(Long userId, Long merchantId, Long addressId,
                                 Long userCouponId, String remark, String deliveryType) {
        Merchant merchant = publicService.requireApprovedMerchant(merchantId);
        String type = normalizeDeliveryType(deliveryType);
        boolean pickup = "PICKUP".equals(type);
        List<CartItem> cartItems = cartService.itemsForOrder(userId, merchantId);
        if (cartItems.isEmpty()) {
            throw new BizException("购物车还是空的，先挑点喜欢的吧");
        }
        validateCartProducts(cartItems);
        Views.Cart cart = cartService.buildCart(merchant, cartItems);
        Views.Address address = pickup || addressId == null ? (pickup ? null : addressService.defaultAddress())
                : addressService.toView(addressService.requireOwned(addressId));
        if (pickup) {
            address = null;
        }

        List<Views.CouponInfo> coupons = couponService.available(userId, merchantId, cart.productAmount());
        Views.CouponInfo selected = null;
        BigDecimal couponAmount = BigDecimal.ZERO.setScale(2);
        if (userCouponId != null) {
            UserCoupon userCoupon = couponService.requireUsable(userId, userCouponId, merchantId, cart.productAmount());
            Coupon coupon = couponService.couponOf(userCoupon);
            couponAmount = publicService.discountFor(coupon, cart.productAmount());
            selected = coupons.stream().filter(c -> Objects.equals(c.userCouponId(), userCouponId))
                    .findFirst().orElse(null);
        }
        BigDecimal deliveryFee = pickup ? BigDecimal.ZERO.setScale(2) : cart.deliveryFee();
        BigDecimal payAmount = AppUtil.maxZero(cart.productAmount().add(cart.packingFee())
                .add(deliveryFee).subtract(couponAmount));
        boolean canSubmit = (pickup || address != null) && !cart.items().isEmpty() && cart.canCheckout();
        String reason = null;
        if (!pickup && address == null) {
            reason = "请选择收货地址";
        } else if (!cart.canCheckout()) {
            reason = "还差 ¥" + cart.minOrderGap() + " 起送";
        }
        return new Views.Preview(Views.MerchantCard.from(merchant), address, cart.items(),
                cart.productAmount(), cart.packingFee(), deliveryFee,
                AppUtil.money(couponAmount), payAmount, selected, coupons, remark, type, canSubmit, reason);
    }

    @Transactional
    public Views.Order create(Long userId, Requests.OrderCreate request) {
        Merchant merchant = publicService.requireApprovedMerchant(request.merchantId());
        List<CartItem> cartItems = cartService.itemsForOrder(userId, request.merchantId());
        if (cartItems.isEmpty()) {
            throw new BizException("购物车还是空的");
        }
        Map<Long, Product> products = validateCartProducts(cartItems);
        Views.Cart cart = cartService.buildCart(merchant, cartItems);
        if (!cart.canCheckout()) {
            throw new BizException("还差 ¥" + cart.minOrderGap() + " 起送");
        }
        String type = normalizeDeliveryType(request.deliveryType());
        boolean pickup = "PICKUP".equals(type);
        UserAddress address = null;
        String fullAddress = "";
        if (!pickup) {
            if (request.addressId() == null) {
                throw new BizException("请选择收货地址");
            }
            address = addressService.requireOwned(request.addressId());
            fullAddress = String.join("", nullSafe(address.getProvince()), nullSafe(address.getCity()),
                    nullSafe(address.getDistrict()), nullSafe(address.getDetail()));
            if (!StringUtils.hasText(fullAddress)) {
                throw new BizException("收货地址不完整，请补充后再下单");
            }
        }
        String merchantFullAddress = merchantFullAddress(merchant);

        UserCoupon userCoupon = null;
        Coupon coupon = null;
        BigDecimal couponAmount = BigDecimal.ZERO.setScale(2);
        if (request.userCouponId() != null) {
            userCoupon = couponService.requireUsable(userId, request.userCouponId(), merchant.getId(),
                    cart.productAmount());
            coupon = couponService.couponOf(userCoupon);
            couponAmount = publicService.discountFor(coupon, cart.productAmount());
        }
        BigDecimal deliveryFee = pickup ? BigDecimal.ZERO.setScale(2) : cart.deliveryFee();
        BigDecimal payAmount = AppUtil.maxZero(cart.productAmount().add(cart.packingFee())
                .add(deliveryFee).subtract(couponAmount));

        BizOrder order = new BizOrder();
        order.setOrderNo(generateOrderNo());
        order.setUserId(userId);
        order.setMerchantId(merchant.getId());
        order.setStatus(OrderStatus.PENDING_PAYMENT);
        order.setDeliveryType(type);
        AppUser user = userMapper.selectById(userId);
        if (pickup) {
            order.setReceiverName(user == null ? "到店自提" : (StringUtils.hasText(user.getNickname())
                    ? user.getNickname() : user.getUsername()));
            order.setReceiverPhone(user == null ? "" : (user.getPhone() == null ? "" : user.getPhone()));
            order.setReceiverAddress(merchantFullAddress);
            Map<String, Object> addressMap = new LinkedHashMap<>();
            addressMap.put("receiver", order.getReceiverName());
            addressMap.put("phone", order.getReceiverPhone());
            addressMap.put("address", merchantFullAddress);
            addressMap.put("pickup", true);
            addressMap.put("latitude", merchant.getLatitude());
            addressMap.put("longitude", merchant.getLongitude());
            try {
                order.setAddressJson(objectMapper.writeValueAsString(addressMap));
            } catch (Exception e) {
                order.setAddressJson("{}");
            }
        } else {
            order.setReceiverName(address.getReceiver());
            order.setReceiverPhone(address.getPhone());
            order.setReceiverAddress(fullAddress);
            order.setAddressJson(addressJson(address, fullAddress));
        }
        order.setProductAmount(cart.productAmount());
        order.setPackingFee(cart.packingFee());
        order.setDeliveryFee(deliveryFee);
        order.setCouponAmount(AppUtil.money(couponAmount));
        order.setPayAmount(payAmount);
        order.setUserCouponId(userCoupon == null ? null : userCoupon.getId());
        order.setCouponName(coupon == null ? null : coupon.getName());
        order.setRemark(request.remark());
        order.setPickupCode(AppUtil.pickupCode());
        order.setEstimatedDeliveryTime(LocalDateTime.now().plusMinutes(pickup ? 20 : 40));
        orderMapper.insert(order);

        int itemIndex = 0;
        for (CartItem cartItem : cartItems) {
            Product product = products.get(cartItem.getProductId());
            if (product == null) {
                continue;
            }
            int affected = productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                    .eq(Product::getId, product.getId())
                    .ge(Product::getStock, cartItem.getQuantity())
                    .setSql("stock = stock - " + cartItem.getQuantity()));
            if (affected == 0) {
                throw new BizException("「" + product.getName() + "」库存不足");
            }
            OrderItem item = new OrderItem();
            item.setOrderId(order.getId());
            item.setProductId(product.getId());
            item.setProductName(product.getName());
            item.setProductImage(product.getImage());
            item.setSpecText(cartItem.getSpecText());
            item.setAddonText(cartItem.getAddonText());
            item.setUnitPrice(AppUtil.money(cartItem.getUnitPrice()));
            item.setQuantity(cartItem.getQuantity());
            item.setTotalPrice(AppUtil.money(cartItem.getUnitPrice()
                    .multiply(BigDecimal.valueOf(cartItem.getQuantity()))));
            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("productId", product.getId());
            snapshot.put("specOptionIds", CartService.parseIds(cartItem.getSpecOptionIds()));
            snapshot.put("addonIds", CartService.parseIds(cartItem.getAddonIds()));
            snapshot.put("price", item.getUnitPrice());
            snapshot.put("quantity", item.getQuantity());
            try {
                item.setSnapshotJson(objectMapper.writeValueAsString(snapshot));
            } catch (Exception e) {
                item.setSnapshotJson("{}");
            }
            orderItemMapper.insert(item);
            itemIndex++;
        }
        if (itemIndex == 0) {
            throw new BizException("购物车商品已失效，请重新选择");
        }
        if (userCoupon != null) {
            couponService.lock(userCoupon, order.getId());
        }
        cartService.clear(merchant.getId());
        addLog(order.getId(), OrderStatus.PENDING_PAYMENT, "订单创建", "USER");
        return toView(order);
    }

    public PageResult<Views.Order> userOrders(Long userId, String status, long page, long size) {
        LambdaQueryWrapper<BizOrder> query = Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getUserId, userId)
                .orderByDesc(BizOrder::getCreatedAt);
        if (StringUtils.hasText(status)) {
            query.eq(BizOrder::getStatus, status.toUpperCase());
        }
        IPage<BizOrder> result = orderMapper.selectPage(new Page<>(page, size), query);
        return PageResult.of(result.getRecords().stream().map(this::toView).toList(),
                result.getTotal(), page, size);
    }

    public Views.Order userOrder(Long userId, String orderNo) {
        BizOrder order = orderMapper.selectOne(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getOrderNo, orderNo)
                .eq(BizOrder::getUserId, userId)
                .last("limit 1"));
        if (order == null) {
            throw BizException.notFound("订单不存在");
        }
        return toView(order);
    }

    @Transactional
    public Views.Order cancelByUser(Long userId, String orderNo) {
        BizOrder order = orderMapper.selectOne(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getOrderNo, orderNo)
                .eq(BizOrder::getUserId, userId)
                .last("limit 1"));
        if (order == null) {
            throw BizException.notFound("订单不存在");
        }
        if (!OrderStatus.PENDING_PAYMENT.equals(order.getStatus())) {
            throw new BizException("当前订单状态不可取消");
        }
        int updated = orderMapper.update(null, Wrappers.<BizOrder>lambdaUpdate()
                .eq(BizOrder::getId, order.getId())
                .eq(BizOrder::getStatus, OrderStatus.PENDING_PAYMENT)
                .set(BizOrder::getStatus, OrderStatus.CANCELLED)
                .set(BizOrder::getCancelReason, "用户主动取消")
                .set(BizOrder::getCancelledAt, LocalDateTime.now()));
        if (updated == 0) {
            throw new BizException("订单状态已变化，请刷新后重试");
        }
        restoreStock(order.getId());
        releaseCoupon(order);
        addLog(order.getId(), OrderStatus.CANCELLED, "用户主动取消", "USER");
        order.setStatus(OrderStatus.CANCELLED);
        order.setCancelReason("用户主动取消");
        order.setCancelledAt(LocalDateTime.now());
        return toView(order);
    }

    @Transactional
    public Views.Order adminCancel(String orderNo, String reason) {
        BizOrder order = requireOrder(orderNo);
        String status = order.getStatus();
        if (OrderStatus.CANCELLED.equals(status)) {
            throw new BizException("订单已取消");
        }
        if (!List.of(OrderStatus.PENDING_PAYMENT, OrderStatus.PAID, OrderStatus.ACCEPTED,
                OrderStatus.PREPARING, OrderStatus.READY, OrderStatus.DELIVERING,
                OrderStatus.COMPLETED).contains(status)) {
            throw new BizException("当前订单状态不可取消");
        }
        String cancelReason = StringUtils.hasText(reason) ? reason.trim() : "管理员取消订单";
        int updated = orderMapper.update(null, Wrappers.<BizOrder>lambdaUpdate()
                .eq(BizOrder::getId, order.getId())
                .eq(BizOrder::getStatus, status)
                .set(BizOrder::getStatus, OrderStatus.CANCELLED)
                .set(BizOrder::getCancelReason, cancelReason)
                .set(BizOrder::getCancelledAt, LocalDateTime.now()));
        if (updated == 0) {
            throw new BizException("订单状态已变化，请刷新后重试");
        }
        if (!OrderStatus.PENDING_PAYMENT.equals(status)) {
            if (OrderStatus.COMPLETED.equals(status)) {
                financeService.reverseSettlement(order, cancelReason);
            } else {
                financeService.recordOrderRefund(order, cancelReason);
            }
        }
        restoreStock(order.getId());
        releaseCoupon(order);
        addLog(order.getId(), OrderStatus.CANCELLED, cancelReason, "ADMIN");
        return toView(requireOrder(orderNo));
    }

    @Transactional
    public Views.Order confirmByUser(Long userId, String orderNo) {
        BizOrder order = orderMapper.selectOne(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getOrderNo, orderNo)
                .eq(BizOrder::getUserId, userId)
                .last("limit 1"));
        if (order == null) {
            throw BizException.notFound("订单不存在");
        }
        boolean pickup = "PICKUP".equals(order.getDeliveryType());
        if (pickup ? !OrderStatus.READY.equals(order.getStatus()) : !OrderStatus.DELIVERING.equals(order.getStatus())) {
            throw new BizException(pickup ? "订单尚未出餐，暂不能确认取餐" : "订单尚未开始配送");
        }
        order.setStatus(OrderStatus.COMPLETED);
        order.setCompletedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        addLog(order.getId(), OrderStatus.COMPLETED, pickup ? "用户确认取餐" : "用户确认收货", "USER");
        financeService.settleOrder(order);
        return toView(order);
    }

    public PageResult<Views.Order> merchantOrders(Long merchantId, String status, long page, long size) {
        LambdaQueryWrapper<BizOrder> query = Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getMerchantId, merchantId)
                .orderByDesc(BizOrder::getCreatedAt);
        if (StringUtils.hasText(status)) {
            query.eq(BizOrder::getStatus, status.toUpperCase());
        }
        IPage<BizOrder> result = orderMapper.selectPage(new Page<>(page, size), query);
        return PageResult.of(result.getRecords().stream().map(this::toView).toList(),
                result.getTotal(), page, size);
    }

    public Views.Order merchantOrder(Long merchantId, String orderNo) {
        BizOrder order = requireMerchantOrder(merchantId, orderNo);
        return toView(order);
    }

    @Transactional
    public Views.Order merchantAction(Long merchantId, String orderNo, String action) {
        BizOrder order = requireMerchantOrder(merchantId, orderNo);
        String normalized = action == null ? "" : action.toLowerCase();
        switch (normalized) {
            case "accept" -> {
                if (!OrderStatus.PAID.equals(order.getStatus())) {
                    throw new BizException("该订单当前不可接单");
                }
                order.setStatus(OrderStatus.ACCEPTED);
                order.setAcceptedAt(LocalDateTime.now());
                orderMapper.updateById(order);
                addLog(order.getId(), OrderStatus.ACCEPTED, "商家已接单", "MERCHANT");
            }
            case "ready" -> {
                if (!OrderStatus.ACCEPTED.equals(order.getStatus())
                        && !OrderStatus.PREPARING.equals(order.getStatus())) {
                    throw new BizException("该订单当前不可出餐");
                }
                order.setStatus(OrderStatus.READY);
                order.setReadyAt(LocalDateTime.now());
                orderMapper.updateById(order);
                addLog(order.getId(), OrderStatus.READY, "餐品已出餐，等待骑手取餐", "MERCHANT");
            }
            case "pickup" -> {
                if (!"PICKUP".equals(order.getDeliveryType()) || !OrderStatus.READY.equals(order.getStatus())) {
                    throw new BizException("只有待取餐的自提订单可以确认已取餐");
                }
                order.setStatus(OrderStatus.COMPLETED);
                order.setCompletedAt(LocalDateTime.now());
                orderMapper.updateById(order);
                addLog(order.getId(), OrderStatus.COMPLETED, "商家确认已取餐", "MERCHANT");
                financeService.settleOrder(order);
            }
            case "reject" -> {
                if (!OrderStatus.PAID.equals(order.getStatus())) {
                    throw new BizException("只能拒绝待接单的订单");
                }
                order.setStatus(OrderStatus.CANCELLED);
                order.setCancelReason("商家拒单，款项将原路退回");
                order.setCancelledAt(LocalDateTime.now());
                orderMapper.updateById(order);
                restoreStock(order.getId());
                releaseCoupon(order);
                addLog(order.getId(), OrderStatus.CANCELLED, "商家拒单，已发起退款", "MERCHANT");
                financeService.recordOrderRefund(order, "商家拒单退款");
            }
            default -> throw new BizException("不支持的订单操作");
        }
        return toView(order);
    }

    @Transactional
    public void markPaid(String orderNo, String payType, String transactionId, BigDecimal paidAmount) {
        BizOrder order = orderMapper.selectOne(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getOrderNo, orderNo).last("limit 1"));
        if (order == null) {
            throw BizException.notFound("订单不存在");
        }
        if (!OrderStatus.PENDING_PAYMENT.equals(order.getStatus())) {
            return;
        }
        if (paidAmount != null && order.getPayAmount().compareTo(paidAmount) != 0) {
            throw new BizException("支付金额与订单金额不一致");
        }
        int updated = orderMapper.update(null, Wrappers.<BizOrder>lambdaUpdate()
                .eq(BizOrder::getId, order.getId())
                .eq(BizOrder::getStatus, OrderStatus.PENDING_PAYMENT)
                .set(BizOrder::getStatus, OrderStatus.PAID)
                .set(BizOrder::getPayType, payType)
                .set(BizOrder::getTransactionId, transactionId)
                .set(BizOrder::getPayTime, LocalDateTime.now()));
        if (updated == 0) {
            return;
        }
        if (order.getUserCouponId() != null) {
            UserCoupon userCoupon = couponService.findByUserCouponId(order.getUserCouponId());
            if (userCoupon != null) {
                couponService.markUsed(userCoupon);
            }
        }
        List<OrderItem> items = items(order.getId());
        for (OrderItem item : items) {
            if (item.getProductId() != null) {
                productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                        .eq(Product::getId, item.getProductId())
                        .setSql("sales = sales + " + item.getQuantity()));
            }
        }
        addLog(order.getId(), OrderStatus.PAID, "微信支付成功", "SYSTEM");
        order.setStatus(OrderStatus.PAID);
        order.setPayType(payType);
        order.setTransactionId(transactionId);
        order.setPayTime(LocalDateTime.now());
        financeService.recordOrderPaid(order);
    }

    public BizOrder requireOrder(String orderNo) {
        BizOrder order = orderMapper.selectOne(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getOrderNo, orderNo).last("limit 1"));
        if (order == null) {
            throw BizException.notFound("订单不存在");
        }
        return order;
    }

    public BizOrder requireUserOrder(Long userId, String orderNo) {
        BizOrder order = requireOrder(orderNo);
        if (!Objects.equals(order.getUserId(), userId)) {
            throw BizException.forbidden("无权查看该订单");
        }
        return order;
    }

    public Views.Dashboard merchantDashboard(Long merchantId) {
        LocalDateTime today = LocalDateTime.now().toLocalDate().atStartOfDay();
        List<BizOrder> todayOrders = orderMapper.selectList(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getMerchantId, merchantId)
                .ge(BizOrder::getCreatedAt, today));
        BigDecimal revenue = todayOrders.stream()
                .filter(o -> !OrderStatus.CANCELLED.equals(o.getStatus())
                        && !OrderStatus.PENDING_PAYMENT.equals(o.getStatus()))
                .map(BizOrder::getPayAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long waiting = orderMapper.selectCount(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getMerchantId, merchantId)
                .eq(BizOrder::getStatus, OrderStatus.PAID));
        long preparing = orderMapper.selectCount(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getMerchantId, merchantId)
                .in(BizOrder::getStatus, OrderStatus.ACCEPTED, OrderStatus.PREPARING));
        long products = productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .eq(Product::getMerchantId, merchantId));
        long couponCount = couponServiceCount(merchantId);
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("todayOrders", todayOrders.size());
        stats.put("todayRevenue", AppUtil.money(revenue));
        stats.put("waitingOrders", waiting);
        stats.put("preparingOrders", preparing);
        stats.put("productCount", products);
        stats.put("couponCount", couponCount);
        stats.put("averageOrder", todayOrders.isEmpty() ? 0
                : AppUtil.money(revenue.divide(BigDecimal.valueOf(todayOrders.size()), 2, java.math.RoundingMode.HALF_UP)));
        List<Views.Order> recent = orderMapper.selectList(Wrappers.<BizOrder>lambdaQuery()
                        .eq(BizOrder::getMerchantId, merchantId)
                        .orderByDesc(BizOrder::getCreatedAt)
                        .last("limit 5"))
                .stream().map(this::toView).toList();
        List<Views.ProductCard> top = publicService.productCards(productMapper.selectList(
                Wrappers.<Product>lambdaQuery()
                        .eq(Product::getMerchantId, merchantId)
                        .orderByDesc(Product::getSales)
                        .last("limit 5")));
        return new Views.Dashboard(stats, recent, top);
    }

    public List<Views.Order> riderHall() {
        return orderMapper.selectList(Wrappers.<BizOrder>lambdaQuery()
                        .eq(BizOrder::getStatus, OrderStatus.READY)
                        .isNull(BizOrder::getRiderId)
                        .and(w -> w.eq(BizOrder::getDeliveryType, "DELIVERY")
                                .or().isNull(BizOrder::getDeliveryType))
                        .orderByAsc(BizOrder::getReadyAt)
                        .last("limit 50"))
                .stream().map(this::toView).toList();
    }

    public PageResult<Views.Order> riderOrders(Long riderId, String status, long page, long size) {
        LambdaQueryWrapper<BizOrder> query = Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getRiderId, riderId)
                .orderByDesc(BizOrder::getCreatedAt);
        if (StringUtils.hasText(status)) {
            query.eq(BizOrder::getStatus, status.toUpperCase());
        }
        IPage<BizOrder> result = orderMapper.selectPage(new Page<>(page, size), query);
        return PageResult.of(result.getRecords().stream().map(this::toView).toList(),
                result.getTotal(), page, size);
    }

    @Transactional
    public Views.Order riderAccept(Long riderId, String orderNo) {
        BizOrder order = requireOrder(orderNo);
        if (!OrderStatus.READY.equals(order.getStatus())) {
            throw new BizException("订单已被其他骑手接走或还未出餐");
        }
        if (order.getRiderId() != null) {
            throw new BizException("订单已被其他骑手接走");
        }
        int updated = orderMapper.update(null, Wrappers.<BizOrder>lambdaUpdate()
                .eq(BizOrder::getId, order.getId())
                .eq(BizOrder::getStatus, OrderStatus.READY)
                .isNull(BizOrder::getRiderId)
                .set(BizOrder::getRiderId, riderId)
                .set(BizOrder::getStatus, OrderStatus.DELIVERING)
                .set(BizOrder::getDeliveringAt, LocalDateTime.now()));
        if (updated == 0) {
            throw new BizException("手慢了，订单已被其他骑手接走");
        }
        addLog(order.getId(), OrderStatus.DELIVERING, "骑手已接单，正在赶往商家", "RIDER");
        return toView(requireOrder(orderNo));
    }

    @Transactional
    public Views.Order riderComplete(Long riderId, String orderNo) {
        BizOrder order = requireOrder(orderNo);
        if (!Objects.equals(order.getRiderId(), riderId)) {
            throw BizException.forbidden("无权操作该订单");
        }
        if (!OrderStatus.DELIVERING.equals(order.getStatus())) {
            throw new BizException("当前订单状态不可完成配送");
        }
        order.setStatus(OrderStatus.COMPLETED);
        order.setCompletedAt(LocalDateTime.now());
        orderMapper.updateById(order);
        riderMapper.update(null, Wrappers.<Rider>lambdaUpdate()
                .eq(Rider::getId, riderId)
                .setSql("order_count = order_count + 1"));
        addLog(order.getId(), OrderStatus.COMPLETED, "订单已送达", "RIDER");
        financeService.settleOrder(order);
        return toView(order);
    }

    public Views.Order riderOrder(Long riderId, String orderNo) {
        BizOrder order = requireOrder(orderNo);
        if (!Objects.equals(order.getRiderId(), riderId)) {
            throw BizException.forbidden("无权查看该订单");
        }
        return toView(order);
    }

    public Map<String, Object> riderStats(Long riderId) {
        LocalDateTime today = LocalDateTime.now().toLocalDate().atStartOfDay();
        List<BizOrder> todayOrders = orderMapper.selectList(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getRiderId, riderId)
                .ge(BizOrder::getCreatedAt, today));
        long completed = todayOrders.stream()
                .filter(o -> OrderStatus.COMPLETED.equals(o.getStatus())).count();
        BigDecimal deliveryIncome = todayOrders.stream()
                .filter(o -> OrderStatus.COMPLETED.equals(o.getStatus()))
                .map(BizOrder::getDeliveryFee)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        long delivering = orderMapper.selectCount(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getRiderId, riderId)
                .eq(BizOrder::getStatus, OrderStatus.DELIVERING));
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("todayCompleted", completed);
        stats.put("todayIncome", AppUtil.money(deliveryIncome));
        stats.put("delivering", delivering);
        stats.put("todayOrders", todayOrders.size());
        stats.put("hallCount", orderMapper.selectCount(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getStatus, OrderStatus.READY)
                .isNull(BizOrder::getRiderId)));
        return stats;
    }

    public PageResult<Views.Order> adminOrders(String status, String keyword, long page, long size) {
        LambdaQueryWrapper<BizOrder> query = Wrappers.<BizOrder>lambdaQuery()
                .orderByDesc(BizOrder::getCreatedAt);
        if (StringUtils.hasText(status)) {
            query.eq(BizOrder::getStatus, status.toUpperCase());
        }
        if (StringUtils.hasText(keyword)) {
            String key = keyword.trim();
            query.and(w -> w.like(BizOrder::getOrderNo, key)
                    .or().like(BizOrder::getReceiverName, key)
                    .or().like(BizOrder::getReceiverPhone, key));
        }
        IPage<BizOrder> result = orderMapper.selectPage(new Page<>(page, size), query);
        return PageResult.of(result.getRecords().stream().map(this::toView).toList(),
                result.getTotal(), page, size);
    }

    @Scheduled(fixedDelay = 60_000)
    @Transactional
    public void cancelExpiredOrders() {
        List<BizOrder> expired = orderMapper.selectList(Wrappers.<BizOrder>lambdaQuery()
                .eq(BizOrder::getStatus, OrderStatus.PENDING_PAYMENT)
                .lt(BizOrder::getCreatedAt, LocalDateTime.now().minusMinutes(15))
                .last("limit 50"));
        for (BizOrder order : expired) {
            int updated = orderMapper.update(null, Wrappers.<BizOrder>lambdaUpdate()
                    .eq(BizOrder::getId, order.getId())
                    .eq(BizOrder::getStatus, OrderStatus.PENDING_PAYMENT)
                    .set(BizOrder::getStatus, OrderStatus.CANCELLED)
                    .set(BizOrder::getCancelReason, "超时未支付，系统自动取消")
                    .set(BizOrder::getCancelledAt, LocalDateTime.now()));
            if (updated > 0) {
                restoreStock(order.getId());
                releaseCoupon(order);
                addLog(order.getId(), OrderStatus.CANCELLED, "超时未支付，系统自动取消", "SYSTEM");
            }
        }
        if (!expired.isEmpty()) {
            log.info("Cancelled {} expired unpaid orders", expired.size());
        }
    }

    public Views.Order toView(BizOrder order) {
        Merchant merchant = merchantMapper.selectById(order.getMerchantId());
        Rider rider = order.getRiderId() == null ? null : riderMapper.selectById(order.getRiderId());
        List<Views.OrderItemLine> lines = items(order.getId()).stream()
                .map(item -> new Views.OrderItemLine(item.getId(), item.getProductId(), item.getProductName(),
                        item.getProductImage(), item.getSpecText(), item.getAddonText(),
                        AppUtil.money(item.getUnitPrice()), item.getQuantity(),
                        AppUtil.money(item.getTotalPrice())))
                .toList();
        List<Views.StatusLog> timeline = statusLogMapper.selectList(Wrappers.<OrderStatusLog>lambdaQuery()
                        .eq(OrderStatusLog::getOrderId, order.getId())
                        .orderByAsc(OrderStatusLog::getCreatedAt))
                .stream().map(log -> new Views.StatusLog(log.getStatus(), OrderStatus.text(log.getStatus()),
                        log.getRemark(), log.getCreatedAt()))
                .toList();
        String merchantAddress = merchant == null ? "" : String.join("",
                merchant.getProvince() == null ? "" : merchant.getProvince(),
                merchant.getCity() == null ? "" : merchant.getCity(),
                merchant.getDistrict() == null ? "" : merchant.getDistrict(),
                merchant.getAddress() == null ? "" : merchant.getAddress());
        BigDecimal receiverLatitude = jsonDecimal(order.getAddressJson(), "latitude");
        BigDecimal receiverLongitude = jsonDecimal(order.getAddressJson(), "longitude");
        String statusHint = OrderStatus.hint(order.getStatus());
        if ("PICKUP".equals(order.getDeliveryType()) && OrderStatus.READY.equals(order.getStatus())) {
            statusHint = "餐品已出餐，请到店凭取餐码取餐";
        }
        return new Views.Order(order.getId(), order.getOrderNo(), order.getUserId(), order.getMerchantId(),
                merchant == null ? "" : merchant.getShopName(), merchant == null ? "" : merchant.getLogo(),
                merchantAddress, merchant == null ? "" : merchant.getContactPhone(),
                merchant == null ? null : merchant.getLatitude(),
                merchant == null ? null : merchant.getLongitude(),
                order.getRiderId(), rider == null ? null : rider.getName(), rider == null ? null : rider.getPhone(),
                order.getStatus(), order.getDeliveryType(), OrderStatus.text(order.getStatus()), statusHint,
                order.getReceiverName(), order.getReceiverPhone(), order.getReceiverAddress(),
                receiverLatitude, receiverLongitude, lines,
                AppUtil.money(order.getProductAmount()), AppUtil.money(order.getPackingFee()),
                AppUtil.money(order.getDeliveryFee()), AppUtil.money(order.getCouponAmount()),
                AppUtil.money(order.getPayAmount()), order.getCouponName(), order.getRemark(),
                order.getPickupCode(), order.getPayType(), order.getPayTime(), order.getTransactionId(),
                order.getEstimatedDeliveryTime(), order.getCreatedAt(), order.getAcceptedAt(),
                order.getReadyAt(), order.getDeliveringAt(), order.getCompletedAt(),
                order.getCancelledAt(), timeline,
                OrderStatus.PENDING_PAYMENT.equals(order.getStatus()),
                OrderStatus.PENDING_PAYMENT.equals(order.getStatus()),
                OrderStatus.DELIVERING.equals(order.getStatus())
                        || ("PICKUP".equals(order.getDeliveryType()) && OrderStatus.READY.equals(order.getStatus())));
    }

    public List<OrderItem> items(Long orderId) {
        return orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .eq(OrderItem::getOrderId, orderId)
                .orderByAsc(OrderItem::getId));
    }

    private BizOrder requireMerchantOrder(Long merchantId, String orderNo) {
        BizOrder order = requireOrder(orderNo);
        if (!Objects.equals(order.getMerchantId(), merchantId)) {
            throw BizException.forbidden("无权操作该订单");
        }
        return order;
    }

    private Map<Long, Product> validateCartProducts(List<CartItem> items) {
        Map<Long, Product> products = cartService.productMap(items);
        for (CartItem item : items) {
            Product product = products.get(item.getProductId());
            if (product == null) {
                throw new BizException("购物车中有商品已被删除，请重新选择");
            }
            if (!BizStatus.ON.equals(product.getStatus())) {
                throw new BizException("「" + product.getName() + "」已下架，请重新选择");
            }
            if (product.getStock() != null && product.getStock() < item.getQuantity()) {
                throw new BizException("「" + product.getName() + "」库存不足");
            }
        }
        return products;
    }

    private void restoreStock(Long orderId) {
        for (OrderItem item : items(orderId)) {
            if (item.getProductId() != null) {
                productMapper.update(null, Wrappers.<Product>lambdaUpdate()
                        .eq(Product::getId, item.getProductId())
                        .setSql("stock = stock + " + item.getQuantity()));
            }
        }
    }

    private void releaseCoupon(BizOrder order) {
        if (order.getUserCouponId() == null) {
            return;
        }
        UserCoupon userCoupon = couponService.findByUserCouponId(order.getUserCouponId());
        couponService.release(userCoupon);
    }

    private void addLog(Long orderId, String status, String remark, String operator) {
        OrderStatusLog log = new OrderStatusLog();
        log.setOrderId(orderId);
        log.setStatus(status);
        log.setRemark(remark);
        log.setOperatorType(operator);
        statusLogMapper.insert(log);
    }

    private long couponServiceCount(Long merchantId) {
        return couponService.countByMerchant(merchantId);
    }

    private String normalizeDeliveryType(String value) {
        return "PICKUP".equalsIgnoreCase(value == null ? "" : value.trim()) ? "PICKUP" : "DELIVERY";
    }

    private String merchantFullAddress(Merchant merchant) {
        return String.join("", nullSafe(merchant.getProvince()), nullSafe(merchant.getCity()),
                nullSafe(merchant.getDistrict()), nullSafe(merchant.getAddress()));
    }

    private String addressJson(UserAddress address, String fullAddress) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("receiver", address.getReceiver());
        map.put("phone", address.getPhone());
        map.put("address", fullAddress);
        map.put("label", address.getLabel());
        map.put("latitude", address.getLatitude());
        map.put("longitude", address.getLongitude());
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }

    private BigDecimal jsonDecimal(String json, String field) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(json);
            JsonNode value = node.get(field);
            return value == null || value.isNull() ? null : value.decimalValue();
        } catch (Exception e) {
            return null;
        }
    }

    private String generateOrderNo() {
        for (int i = 0; i < 5; i++) {
            String no = AppUtil.orderNo();
            if (orderMapper.selectCount(Wrappers.<BizOrder>lambdaQuery()
                    .eq(BizOrder::getOrderNo, no)) == 0) {
                return no;
            }
        }
        throw new BizException("订单号生成失败，请重试");
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }
}

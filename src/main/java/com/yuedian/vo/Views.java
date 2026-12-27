package com.yuedian.vo;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.yuedian.entity.Merchant;
import com.yuedian.entity.Product;
import com.yuedian.entity.Rider;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public final class Views {

    private Views() {
    }

    public record UserInfo(Long id, String username, String nickname, String phone, String avatar,
                           String role, String status) {
    }

    public record AdminAccount(Long id, String username, String nickname, String phone, String avatar,
                               String status, LocalDateTime createdAt, LocalDateTime lastLoginAt) {
    }

    public record Auth(String token, UserInfo user, Merchant merchant, Rider rider,
                       boolean superAdmin, List<String> permissions) {
    }

    public record AdminAccess(Long id, String username, String nickname, String phone, boolean superAdmin,
                              boolean active, List<String> permissions) {
    }

    public record PermissionOption(String key, String label) {
    }

    public record WechatLoginResult(boolean needBindPhone, String bindToken, boolean newUser,
                                    String message, Auth auth) {
    }

    public record SmsSendResult(boolean sent, String message, String debugCode) {
    }

    public record WalletSummary(BigDecimal balance, BigDecimal frozenBalance, BigDecimal totalIncome,
                                BigDecimal totalWithdrawn, List<WalletTransactionView> transactions) {
    }

    public record WalletTransactionView(Long id, String type, BigDecimal amount, BigDecimal balanceAfter,
                                        Long orderId, String orderNo, String remark, LocalDateTime createdAt) {
    }

    public record WithdrawRequestView(Long id, Long accountId, String role, BigDecimal amount,
                                      String accountName, String accountNo, String bankName,
                                      String status, String rejectReason, String applicantName,
                                      LocalDateTime createdAt, LocalDateTime reviewedAt, LocalDateTime paidAt) {
    }

    public record OrderSettlementView(Long id, Long orderId, String orderNo, Long merchantId, Long riderId,
                                      BigDecimal productAmount, BigDecimal packingFee, BigDecimal deliveryFee,
                                      BigDecimal couponAmount, BigDecimal commissionRate, BigDecimal commissionBase,
                                      BigDecimal platformCommission, BigDecimal merchantIncome,
                                      BigDecimal riderIncome, LocalDateTime createdAt) {
    }

    public record MerchantProfile(Merchant merchant, UserInfo account) {
    }

    public record RiderProfile(Rider rider, UserInfo account) {
    }

    public record Banner(String tag, String title, String subtitle, String image, Long merchantId) {
    }

    public record CategoryShort(Long id, String name, String icon, String color) {
    }

    public record MerchantCard(Long id, String shopName, String logo, String cover, String description,
                               BigDecimal rating, Integer monthlySales, BigDecimal deliveryFee,
                               BigDecimal minOrderAmount, BigDecimal packingFee,
                               String businessHours, String address, String notice, String contactPhone) {
        public static MerchantCard from(Merchant m) {
            String fullAddress = String.join("",
                    m.getProvince() == null ? "" : m.getProvince(),
                    m.getCity() == null ? "" : m.getCity(),
                    m.getDistrict() == null ? "" : m.getDistrict(),
                    m.getAddress() == null ? "" : m.getAddress());
            return new MerchantCard(m.getId(), m.getShopName(), m.getLogo(), m.getCover(), m.getDescription(),
                    m.getRating(), m.getMonthlySales(), m.getDeliveryFee(), m.getMinOrderAmount(),
                    m.getPackingFee(), m.getBusinessHours(), fullAddress, m.getNotice(), m.getContactPhone());
        }
    }

    public record SpecOption(Long id, String name, BigDecimal priceDelta, boolean isDefault) {
    }

    public record SpecGroup(Long id, String name, boolean required, boolean multiple,
                            List<SpecOption> options) {
    }

    public record Addon(Long id, String name, BigDecimal price) {
    }

    public record ProductCard(Long id, Long categoryId, String name, String image, String description,
                              BigDecimal price, BigDecimal originalPrice, Integer sales, Integer stock,
                              String status, boolean hasSpecs, List<SpecGroup> specGroups,
                              List<Addon> addons) {
        public static ProductCard basic(Product p) {
            return new ProductCard(p.getId(), p.getCategoryId(), p.getName(), p.getImage(), p.getDescription(),
                    p.getPrice(), p.getOriginalPrice(), p.getSales(), p.getStock(), p.getStatus(), false,
                    List.of(), List.of());
        }
    }

    public record CategoryProducts(Long id, String name, List<ProductCard> products) {
    }

    public record CouponInfo(Long id, Long merchantId, String merchantName, String name, String type,
                             BigDecimal threshold, BigDecimal amount, BigDecimal discount,
                             BigDecimal maxDiscount, Integer remaining, Integer total, Integer validDays,
                             LocalDateTime startTime, LocalDateTime endTime, String description,
                             String shareCode, boolean claimed, boolean applicable, String reason,
                             Long userCouponId) {
    }

    public record Store(MerchantCard merchant, List<CategoryProducts> categories,
                        List<CouponInfo> coupons) {
    }

    public record Home(List<Banner> banners, List<CategoryShort> categories,
                       List<MerchantCard> merchants, List<CouponInfo> coupons) {
    }

    public record CartLine(Long id, Long productId, String name, String image, String specText,
                           String addonText, BigDecimal unitPrice, int quantity, BigDecimal totalPrice,
                           List<Long> specOptionIds, List<Long> addonIds) {
    }

    public record Cart(Long merchantId, MerchantCard merchant, List<CartLine> items,
                       int totalQuantity, BigDecimal productAmount, BigDecimal packingFee,
                       BigDecimal deliveryFee, BigDecimal estimatedTotal, BigDecimal minOrderAmount,
                       boolean canCheckout, BigDecimal minOrderGap) {
    }

    public record Address(Long id, String receiver, String phone, String province, String city,
                          String district, String detail, String label, boolean isDefault,
                          BigDecimal latitude, BigDecimal longitude) {
        public String fullAddress() {
            return String.join("", nullSafe(province), nullSafe(city), nullSafe(district), nullSafe(detail));
        }

        private static String nullSafe(String value) {
            return value == null ? "" : value;
        }
    }

    public record Preview(MerchantCard merchant, Address address, List<CartLine> items,
                          BigDecimal productAmount, BigDecimal packingFee, BigDecimal deliveryFee,
                          BigDecimal couponAmount, BigDecimal payAmount, CouponInfo selectedCoupon,
                          List<CouponInfo> coupons, String remark, String deliveryType,
                          boolean canSubmit, String unavailableReason) {
    }

    public record OrderItemLine(Long id, Long productId, String name, String image, String specText,
                                String addonText, BigDecimal unitPrice, int quantity, BigDecimal totalPrice) {
    }

    public record StatusLog(String status, String text, String remark, LocalDateTime time) {
    }

    public record Order(Long id, String orderNo, Long userId, Long merchantId, String merchantName,
                        String merchantLogo, String merchantAddress, String merchantPhone,
                        BigDecimal merchantLatitude, BigDecimal merchantLongitude,
                        Long riderId, String riderName, String riderPhone,
                        String status, String deliveryType, String statusText, String statusHint,
                        String receiverName, String receiverPhone, String receiverAddress,
                        BigDecimal receiverLatitude, BigDecimal receiverLongitude,
                        List<OrderItemLine> items, BigDecimal productAmount, BigDecimal packingFee,
                        BigDecimal deliveryFee, BigDecimal couponAmount, BigDecimal payAmount,
                        String couponName, String remark, String pickupCode, String payType,
                        LocalDateTime payTime, String transactionId, LocalDateTime estimatedDeliveryTime,
                        LocalDateTime createdAt, LocalDateTime acceptedAt, LocalDateTime readyAt,
                        LocalDateTime deliveringAt, LocalDateTime completedAt,
                        LocalDateTime cancelledAt, List<StatusLog> timeline,
                        boolean canPay, boolean canCancel, boolean canConfirm) {
    }

    public record Dashboard(Map<String, Object> stats, List<Order> recentOrders,
                            List<ProductCard> topProducts) {
    }

    public record AdminMerchant(Merchant merchant, String username, String accountStatus,
                                long productCount, Long accountId) {
    }

    public record AdminRider(Rider rider, String username, String accountStatus, Long accountId) {
    }

    public record AdminProduct(Product product, String merchantName, String categoryName) {
    }

    public record UploadResult(String url, String name, long size) {
    }

    public record ShareCoupon(CouponInfo coupon, MerchantCard merchant, boolean claimed) {
    }

    public record PaymentParams(boolean mock, String orderNo, BigDecimal amount, String appId,
                                String timeStamp, String nonceStr,
                                @JsonProperty("package") String packageValue,
                                String signType, String paySign, String message) {
    }

    public record StorageConfigView(String provider, String endpoint, String region, String bucket,
                                    String accessKey, boolean secretConfigured, String publicBaseUrl,
                                    String pathPrefix, String localDir, boolean active,
                                    String lastTestStatus, String lastTestMessage,
                                    LocalDateTime lastTestAt) {
    }

    public record StorageOverview(String activeProvider, List<StorageConfigView> configs) {
    }

    public record StorageTestResult(boolean success, String provider, String message, long durationMs) {
    }
}

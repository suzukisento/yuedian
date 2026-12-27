package com.yuedian.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public final class Requests {

    private Requests() {
    }

    public record Login(
            @NotBlank(message = "请输入账号") String username,
            @NotBlank(message = "请输入密码") String password,
            @NotBlank(message = "请选择登录身份") String role
    ) {
    }

    public record Register(
            @NotBlank(message = "请输入账号") @Size(min = 3, max = 32, message = "账号长度需为 3-32 位") String username,
            @NotBlank(message = "请输入密码") @Size(min = 6, max = 32, message = "密码长度需为 6-32 位") String password,
            @NotBlank(message = "请选择注册身份") String role,
            String nickname,
            String phone
    ) {
    }

    public record WechatLogin(
            @NotBlank(message = "微信登录凭证不能为空") String code,
            String nickname,
            String avatar,
            String role
    ) {
    }

    public record SmsSend(
            @NotBlank(message = "请输入手机号")
            @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确") String phone,
            @NotBlank(message = "缺少验证场景") String scene,
            String bindToken
    ) {
    }

    public record BindWechatPhone(
            @NotBlank(message = "绑定凭证已失效，请重新微信登录") String bindToken,
            @NotBlank(message = "请输入手机号")
            @Pattern(regexp = "^1\\d{10}$", message = "手机号格式不正确") String phone,
            @NotBlank(message = "请输入短信验证码") @Size(min = 6, max = 6, message = "验证码为 6 位") String code
    ) {
    }

    public record UpdateProfile(
            String nickname,
            String phone,
            String avatar
    ) {
    }

    public record MerchantProfile(
            @NotBlank(message = "请填写店铺名称") String shopName,
            @NotBlank(message = "请上传店铺 Logo") String logo,
            @NotBlank(message = "请上传店铺门头图") String cover,
            String description,
            @NotBlank(message = "请填写联系人") String contactName,
            @NotBlank(message = "请填写联系电话") String contactPhone,
            String province,
            String city,
            String district,
            @NotBlank(message = "请填写详细地址") String address,
            BigDecimal latitude,
            BigDecimal longitude,
            String businessLicense,
            String notice,
            String businessHours,
            @DecimalMin(value = "0", message = "配送费不能为负数") BigDecimal deliveryFee,
            @DecimalMin(value = "0", message = "起送价不能为负数") BigDecimal minOrderAmount,
            @DecimalMin(value = "0", message = "打包费不能为负数") BigDecimal packingFee
    ) {
    }

    public record Category(
            @NotBlank(message = "请填写分类名称") String name,
            Integer sort,
            String status
    ) {
    }

    public record SpecOptionInput(
            @NotBlank(message = "规格选项名称不能为空") String name,
            BigDecimal priceDelta,
            Boolean isDefault
    ) {
    }

    public record SpecGroupInput(
            @NotBlank(message = "规格分组名称不能为空") String name,
            Boolean required,
            Boolean multiple,
            @NotEmpty(message = "每个规格分组至少需要一个选项") List<@Valid SpecOptionInput> options
    ) {
    }

    public record AddonInput(
            @NotBlank(message = "小料名称不能为空") String name,
            @DecimalMin(value = "0", message = "小料价格不能为负数") BigDecimal price
    ) {
    }

    public record ProductSave(
            @NotBlank(message = "请填写商品名称") String name,
            @NotNull(message = "请选择商品分类") Long categoryId,
            @NotBlank(message = "请上传商品图片") String image,
            String description,
            @NotNull(message = "请填写商品价格") @DecimalMin(value = "0.01", message = "商品价格必须大于 0") BigDecimal price,
            BigDecimal originalPrice,
            Integer stock,
            String status,
            Integer sort,
            List<@Valid SpecGroupInput> specGroups,
            List<@Valid AddonInput> addons
    ) {
    }

    public record CouponSave(
            @NotBlank(message = "请填写优惠券名称") String name,
            @NotBlank(message = "请选择优惠类型") String type,
            @DecimalMin(value = "0", message = "使用门槛不能为负数") BigDecimal threshold,
            @DecimalMin(value = "0", message = "优惠金额不能为负数") BigDecimal amount,
            BigDecimal discount,
            BigDecimal maxDiscount,
            @Min(value = 1, message = "发放总量至少为 1") Integer total,
            String startTime,
            String endTime,
            Integer validDays,
            Integer perLimit,
            String status,
            String description
    ) {
    }

    public record CartAdd(
            @NotNull(message = "请选择商品") Long productId,
            List<Long> specOptionIds,
            List<Long> addonIds,
            @NotNull(message = "请选择数量") @Min(value = 1, message = "数量至少为 1") Integer quantity
    ) {
    }

    public record CartQuantity(
            @NotNull(message = "数量不能为空") @Min(value = 1, message = "数量至少为 1") Integer quantity
    ) {
    }

    public record Address(
            @NotBlank(message = "请填写收货人") String receiver,
            @NotBlank(message = "请填写联系电话") String phone,
            String province,
            String city,
            String district,
            @NotBlank(message = "请填写详细地址") String detail,
            String label,
            Boolean isDefault,
            BigDecimal latitude,
            BigDecimal longitude
    ) {
    }

    public record OrderCreate(
            @NotNull(message = "请选择店铺") Long merchantId,
            Long addressId,
            Long userCouponId,
            String remark,
            String deliveryType
    ) {
    }

    public record Audit(
            @NotNull(message = "请选择审核结果") Boolean approved,
            String reason
    ) {
    }

    public record Status(
            @NotBlank(message = "状态不能为空") String status
    ) {
    }

    public record RiderProfile(
            @NotBlank(message = "请填写姓名") String name,
            @NotBlank(message = "请填写手机号") String phone,
            @NotBlank(message = "请填写身份证号") String idCardNo,
            String idCardFront,
            String idCardBack,
            String vehicleType
    ) {
    }

    public record Online(
            @NotNull(message = "在线状态不能为空") Boolean online
    ) {
    }

    public record MockPay(
            @NotBlank(message = "订单号不能为空") String orderNo
    ) {
    }

    public record StorageConfigInput(
            String endpoint,
            String region,
            String bucket,
            String accessKey,
            String secretKey,
            String publicBaseUrl,
            String pathPrefix,
            String localDir
    ) {
    }

    public record StorageProviderInput(
            @NotBlank(message = "请选择存储类型") String provider
    ) {
    }

    public record AdminCreate(
            @NotBlank(message = "请输入管理员账号")
            @Size(min = 3, max = 32, message = "账号长度需为 3-32 位") String username,
            @NotBlank(message = "请输入初始密码")
            @Size(min = 6, max = 32, message = "密码长度需为 6-32 位") String password,
            String nickname,
            String phone
    ) {
    }

    public record AdminUpdate(
            String nickname,
            String phone,
            String avatar
    ) {
    }

    public record PasswordReset(
            @NotBlank(message = "请输入新密码")
            @Size(min = 6, max = 32, message = "密码长度需为 6-32 位") String newPassword
    ) {
    }

    public record CommissionConfig(
            @NotNull(message = "请输入抽成比例")
            @DecimalMin(value = "0.00", message = "抽成比例不能小于 0")
            @DecimalMax(value = "100.00", message = "抽成比例不能大于 100")
            BigDecimal commissionRate
    ) {
    }

    public record WithdrawCreate(
            @NotNull(message = "请输入提现金额")
            @DecimalMin(value = "0.01", message = "提现金额必须大于 0")
            BigDecimal amount,
            @NotBlank(message = "请输入收款人姓名") String accountName,
            @NotBlank(message = "请输入收款账号") String accountNo,
            String bankName
    ) {
    }

    public record WithdrawalReview(
            @NotNull(message = "请选择审核结果") Boolean approved,
            String reason
    ) {
    }

    public record CancelOrder(
            String reason
    ) {
    }

    public record PermissionsUpdate(
            List<String> permissions
    ) {
    }

    public record BatchWithdrawApprove(
            @NotEmpty(message = "请勾选要打款的提现申请") List<Long> ids
    ) {
    }
}

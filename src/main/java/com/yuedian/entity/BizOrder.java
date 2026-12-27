package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("biz_order")
public class BizOrder extends BaseEntity {

    private String orderNo;
    private Long userId;
    private Long merchantId;
    private Long riderId;
    private String status;
    private String deliveryType;
    private String receiverName;
    private String receiverPhone;
    private String receiverAddress;
    private String addressJson;
    private BigDecimal productAmount;
    private BigDecimal packingFee;
    private BigDecimal deliveryFee;
    private BigDecimal couponAmount;
    private BigDecimal payAmount;
    private Long userCouponId;
    private String couponName;
    private String remark;
    private String pickupCode;
    private String payType;
    private LocalDateTime payTime;
    private String transactionId;
    private LocalDateTime estimatedDeliveryTime;
    private LocalDateTime acceptedAt;
    private LocalDateTime readyAt;
    private LocalDateTime deliveringAt;
    private LocalDateTime completedAt;
    private LocalDateTime cancelledAt;
    private String cancelReason;
}

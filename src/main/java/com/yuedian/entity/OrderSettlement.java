package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("order_settlement")
public class OrderSettlement extends BaseEntity {

    private Long orderId;
    private String orderNo;
    private Long merchantId;
    private Long riderId;
    private BigDecimal productAmount;
    private BigDecimal packingFee;
    private BigDecimal deliveryFee;
    private BigDecimal couponAmount;
    private BigDecimal commissionRate;
    private BigDecimal commissionBase;
    private BigDecimal platformCommission;
    private BigDecimal merchantIncome;
    private BigDecimal riderIncome;
}

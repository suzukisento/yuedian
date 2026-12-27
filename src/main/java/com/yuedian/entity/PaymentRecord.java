package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("payment_record")
public class PaymentRecord extends BaseEntity {

    private String orderNo;
    private Long userId;
    private String provider;
    private BigDecimal amount;
    private String status;
    private String transactionId;
    private String prepayId;
    private String rawResponse;
}

package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("wallet_transaction")
public class WalletTransaction extends BaseEntity {

    private Long walletId;
    private Long accountId;
    private String role;
    private Long orderId;
    private String orderNo;
    private String type;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private String remark;
}

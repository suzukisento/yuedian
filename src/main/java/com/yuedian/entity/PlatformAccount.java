package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("platform_account")
public class PlatformAccount extends BaseEntity {

    private BigDecimal balance;
    private BigDecimal escrowBalance;
    private BigDecimal commissionIncome;
    private BigDecimal withdrawnTotal;
}

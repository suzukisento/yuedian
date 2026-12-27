package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("platform_transaction")
public class PlatformTransaction extends BaseEntity {

    private String type;
    private BigDecimal amount;
    private BigDecimal balanceAfter;
    private BigDecimal escrowAfter;
    private String orderNo;
    private String remark;
}

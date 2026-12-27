package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("merchant_audit_log")
public class MerchantAuditLog extends BaseEntity {

    private Long merchantId;
    private Long adminId;
    private String action;
    private String reason;
}

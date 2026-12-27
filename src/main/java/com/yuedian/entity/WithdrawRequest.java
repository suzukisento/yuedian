package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("withdraw_request")
public class WithdrawRequest extends BaseEntity {

    private Long accountId;
    private String role;
    private BigDecimal amount;
    private String accountName;
    private String accountNo;
    private String bankName;
    private String status;
    private String rejectReason;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime paidAt;
}

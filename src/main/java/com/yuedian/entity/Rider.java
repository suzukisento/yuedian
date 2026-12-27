package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("rider")
public class Rider extends BaseEntity {

    private Long accountId;
    private String name;
    private String phone;
    private String idCardNo;
    private String idCardFront;
    private String idCardBack;
    private String vehicleType;
    private String status;
    private Integer online;
    private BigDecimal rating;
    private Integer orderCount;
    private String rejectReason;
}

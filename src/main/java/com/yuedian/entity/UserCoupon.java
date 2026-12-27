package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("user_coupon")
public class UserCoupon extends BaseEntity {

    private Long couponId;
    private Long userId;
    private String status;
    private Long orderId;
    private LocalDateTime expireTime;
    private LocalDateTime usedTime;
}

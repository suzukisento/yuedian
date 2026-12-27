package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("app_user")
public class AppUser extends BaseEntity {

    private String username;
    private String password;
    private String role;
    private String nickname;
    private String phone;
    private String avatar;
    private String openid;
    private String status;
    private Integer tokenVersion;
    private Integer superAdmin;
    private LocalDateTime lastLoginAt;
}

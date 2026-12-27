package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("admin_permission")
public class AdminPermission extends BaseEntity {

    private Long accountId;
    private String permissionKey;
}

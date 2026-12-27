package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("merchant_category")
public class MerchantCategory extends BaseEntity {

    private Long merchantId;
    private String name;
    private Integer sort;
    private String status;
}

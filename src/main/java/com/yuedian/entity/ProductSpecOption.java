package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_spec_option")
public class ProductSpecOption extends BaseEntity {

    private Long groupId;
    private String name;
    private BigDecimal priceDelta;
    private Integer sort;
    private Integer defaultFlag;
}

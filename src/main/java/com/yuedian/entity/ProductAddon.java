package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_addon")
public class ProductAddon extends BaseEntity {

    private Long productId;
    private String name;
    private BigDecimal price;
    private Integer sort;
    private String status;
}

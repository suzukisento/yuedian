package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("product_spec_group")
public class ProductSpecGroup extends BaseEntity {

    private Long productId;
    private String name;
    private Integer requiredFlag;
    private Integer multipleFlag;
    private Integer sort;
}

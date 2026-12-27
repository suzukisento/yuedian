package com.yuedian.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.math.BigDecimal;

@Data
@EqualsAndHashCode(callSuper = true)
@TableName("cart_item")
public class CartItem extends BaseEntity {

    private Long userId;
    private Long merchantId;
    private Long productId;
    private String specOptionIds;
    private String addonIds;
    private String specText;
    private String addonText;
    private BigDecimal unitPrice;
    private Integer quantity;
    private String configKey;
}

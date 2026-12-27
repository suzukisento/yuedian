package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuedian.common.AppUtil;
import com.yuedian.common.BizException;
import com.yuedian.common.BizStatus;
import com.yuedian.entity.Coupon;
import com.yuedian.entity.Merchant;
import com.yuedian.entity.MerchantCategory;
import com.yuedian.entity.Product;
import com.yuedian.entity.ProductAddon;
import com.yuedian.entity.ProductSpecGroup;
import com.yuedian.entity.ProductSpecOption;
import com.yuedian.mapper.CouponMapper;
import com.yuedian.mapper.MerchantCategoryMapper;
import com.yuedian.mapper.MerchantMapper;
import com.yuedian.mapper.ProductAddonMapper;
import com.yuedian.mapper.ProductMapper;
import com.yuedian.mapper.ProductSpecGroupMapper;
import com.yuedian.mapper.ProductSpecOptionMapper;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PublicService {

    private final MerchantMapper merchantMapper;
    private final MerchantCategoryMapper categoryMapper;
    private final ProductMapper productMapper;
    private final ProductSpecGroupMapper specGroupMapper;
    private final ProductSpecOptionMapper specOptionMapper;
    private final ProductAddonMapper addonMapper;
    private final CouponMapper couponMapper;

    public Views.Home home(String keyword) {
        List<Views.MerchantCard> cards = approvedMerchants(keyword);
        List<Views.Banner> banners = List.of(
                new Views.Banner("本周主推", "鲜果茶第二杯半价", "茶山有喜 · 每周三限定", "seed/shop-tea.jpg", 1L),
                new Views.Banner("一人食", "炭火烧肉饭上新", "炙野食堂 · 11:00 前免配送费", "seed/shop-rice.jpg", 2L),
                new Views.Banner("下午茶", "小满甜品 8 折", "把今天的甜，留给自己", "seed/shop-dessert.jpg", 3L)
        );
        List<Views.CategoryShort> categories = List.of(
                new Views.CategoryShort(1L, "奶茶饮品", "drink", "#6C4BF4"),
                new Views.CategoryShort(2L, "快餐简餐", "rice", "#FF7A59"),
                new Views.CategoryShort(3L, "甜品烘焙", "cake", "#F45B9A"),
                new Views.CategoryShort(4L, "咖啡", "coffee", "#9A6B4F"),
                new Views.CategoryShort(5L, "轻食", "salad", "#3FAE7C"),
                new Views.CategoryShort(6L, "夜宵", "night", "#4B5CC4")
        );
        List<Coupon> activeCoupons = activeCoupons(null);
        Map<Long, Views.MerchantCard> byId = cards.stream()
                .collect(Collectors.toMap(Views.MerchantCard::id, Function.identity(), (a, b) -> a));
        List<Views.CouponInfo> coupons = activeCoupons.stream()
                .filter(c -> byId.containsKey(c.getMerchantId()))
                .sorted(Comparator.comparing(Coupon::getAmount).reversed())
                .limit(4)
                .map(c -> toCouponInfo(c, byId.get(c.getMerchantId()).shopName(), false, null))
                .toList();
        return new Views.Home(banners, categories, cards, coupons);
    }

    public List<Views.MerchantCard> approvedMerchants(String keyword) {
        var query = Wrappers.<Merchant>lambdaQuery()
                .eq(Merchant::getStatus, BizStatus.APPROVED)
                .orderByDesc(Merchant::getMonthlySales)
                .orderByDesc(Merchant::getRating);
        if (StringUtils.hasText(keyword)) {
            String key = keyword.trim();
            query.and(w -> w.like(Merchant::getShopName, key)
                    .or().like(Merchant::getDescription, key)
                    .or().like(Merchant::getAddress, key));
        }
        return merchantMapper.selectList(query).stream().map(Views.MerchantCard::from).toList();
    }

    public Views.Store store(Long merchantId) {
        Merchant merchant = requireApprovedMerchant(merchantId);
        List<MerchantCategory> categories = categoryMapper.selectList(Wrappers.<MerchantCategory>lambdaQuery()
                .eq(MerchantCategory::getMerchantId, merchantId)
                .eq(MerchantCategory::getStatus, BizStatus.ON)
                .orderByAsc(MerchantCategory::getSort)
                .orderByAsc(MerchantCategory::getId));
        List<Product> products = productMapper.selectList(Wrappers.<Product>lambdaQuery()
                .eq(Product::getMerchantId, merchantId)
                .eq(Product::getStatus, BizStatus.ON)
                .orderByAsc(Product::getSort)
                .orderByAsc(Product::getId));
        List<Views.ProductCard> cards = productCards(products);
        Map<Long, List<Views.ProductCard>> byCategory = cards.stream()
                .filter(c -> c.categoryId() != null)
                .collect(Collectors.groupingBy(Views.ProductCard::categoryId, LinkedHashMap::new, Collectors.toList()));
        List<Views.CategoryProducts> categoryProducts = categories.stream()
                .map(c -> new Views.CategoryProducts(c.getId(), c.getName(),
                        byCategory.getOrDefault(c.getId(), List.of())))
                .toList();
        List<Views.CouponInfo> coupons = activeCoupons(merchantId).stream()
                .map(c -> toCouponInfo(c, merchant.getShopName(), false, null))
                .toList();
        return new Views.Store(Views.MerchantCard.from(merchant), categoryProducts, coupons);
    }

    public Views.ShareCoupon shareCoupon(String shareCode) {
        Coupon coupon = couponMapper.selectOne(Wrappers.<Coupon>lambdaQuery()
                .eq(Coupon::getShareCode, shareCode).last("limit 1"));
        if (coupon == null) {
            throw BizException.notFound("优惠券不存在或已被删除");
        }
        Merchant merchant = merchantMapper.selectById(coupon.getMerchantId());
        if (merchant == null) {
            throw BizException.notFound("商家不存在");
        }
        boolean active = isCouponActive(coupon);
        if (!active) {
            throw new BizException("这张优惠券已经过期或已停止发放");
        }
        return new Views.ShareCoupon(toCouponInfo(coupon, merchant.getShopName(), false, null),
                Views.MerchantCard.from(merchant), false);
    }

    public Merchant requireApprovedMerchant(Long merchantId) {
        Merchant merchant = merchantMapper.selectById(merchantId);
        if (merchant == null) {
            throw BizException.notFound("店铺不存在");
        }
        if (!BizStatus.APPROVED.equals(merchant.getStatus())) {
            throw new BizException("店铺暂未营业");
        }
        return merchant;
    }

    public List<Views.ProductCard> productCards(List<Product> products) {
        if (products.isEmpty()) {
            return List.of();
        }
        List<Long> ids = products.stream().map(Product::getId).toList();
        List<ProductSpecGroup> groups = specGroupMapper.selectList(Wrappers.<ProductSpecGroup>lambdaQuery()
                .in(ProductSpecGroup::getProductId, ids)
                .orderByAsc(ProductSpecGroup::getSort)
                .orderByAsc(ProductSpecGroup::getId));
        Map<Long, List<ProductSpecGroup>> groupsByProduct = groups.stream()
                .collect(Collectors.groupingBy(ProductSpecGroup::getProductId));
        List<Long> groupIds = groups.stream().map(ProductSpecGroup::getId).toList();
        Map<Long, List<ProductSpecOption>> optionsByGroup = groupIds.isEmpty() ? Map.of()
                : specOptionMapper.selectList(Wrappers.<ProductSpecOption>lambdaQuery()
                .in(ProductSpecOption::getGroupId, groupIds)
                .orderByAsc(ProductSpecOption::getSort)
                .orderByAsc(ProductSpecOption::getId)).stream()
                .collect(Collectors.groupingBy(ProductSpecOption::getGroupId));
        Map<Long, List<ProductAddon>> addonsByProduct = addonMapper.selectList(Wrappers.<ProductAddon>lambdaQuery()
                        .in(ProductAddon::getProductId, ids)
                        .eq(ProductAddon::getStatus, BizStatus.ON)
                        .orderByAsc(ProductAddon::getSort))
                .stream().collect(Collectors.groupingBy(ProductAddon::getProductId));

        return products.stream().map(product -> {
            List<Views.SpecGroup> specGroups = groupsByProduct.getOrDefault(product.getId(), List.of()).stream()
                    .map(group -> new Views.SpecGroup(group.getId(), group.getName(),
                            Integer.valueOf(1).equals(group.getRequiredFlag()),
                            Integer.valueOf(1).equals(group.getMultipleFlag()),
                            optionsByGroup.getOrDefault(group.getId(), List.of()).stream()
                                    .map(option -> new Views.SpecOption(option.getId(), option.getName(),
                                            AppUtil.money(option.getPriceDelta()),
                                            Integer.valueOf(1).equals(option.getDefaultFlag())))
                                    .toList()))
                    .toList();
            List<Views.Addon> addons = addonsByProduct.getOrDefault(product.getId(), List.of()).stream()
                    .map(addon -> new Views.Addon(addon.getId(), addon.getName(), AppUtil.money(addon.getPrice())))
                    .toList();
            return new Views.ProductCard(product.getId(), product.getCategoryId(), product.getName(),
                    product.getImage(), product.getDescription(), AppUtil.money(product.getPrice()),
                    AppUtil.money(product.getOriginalPrice()), product.getSales(), product.getStock(),
                    product.getStatus(), !specGroups.isEmpty(), specGroups, addons);
        }).toList();
    }

    public List<Coupon> activeCoupons(Long merchantId) {
        var query = Wrappers.<Coupon>lambdaQuery()
                .eq(Coupon::getStatus, BizStatus.ON)
                .and(w -> w.isNull(Coupon::getEndTime).or().gt(Coupon::getEndTime, LocalDateTime.now()))
                .orderByDesc(Coupon::getCreatedAt);
        if (merchantId != null) {
            query.eq(Coupon::getMerchantId, merchantId);
        }
        return couponMapper.selectList(query);
    }

    public boolean isCouponActive(Coupon coupon) {
        if (!BizStatus.ON.equals(coupon.getStatus())) {
            return false;
        }
        LocalDateTime now = LocalDateTime.now();
        if (coupon.getStartTime() != null && coupon.getStartTime().isAfter(now)) {
            return false;
        }
        return coupon.getEndTime() == null || coupon.getEndTime().isAfter(now);
    }

    public Views.CouponInfo toCouponInfo(Coupon coupon, String merchantName, boolean claimed, String reason) {
        int remaining = Math.max(0, (coupon.getTotal() == null ? 0 : coupon.getTotal())
                - (coupon.getReceived() == null ? 0 : coupon.getReceived()));
        return new Views.CouponInfo(coupon.getId(), coupon.getMerchantId(), merchantName, coupon.getName(),
                coupon.getType(), AppUtil.money(coupon.getThreshold()), AppUtil.money(coupon.getAmount()),
                coupon.getDiscount(), AppUtil.money(coupon.getMaxDiscount()), remaining, coupon.getTotal(),
                coupon.getValidDays(), coupon.getStartTime(), coupon.getEndTime(), coupon.getDescription(),
                coupon.getShareCode(), claimed, reason == null, reason, null);
    }

    public BigDecimal discountFor(Coupon coupon, BigDecimal productAmount) {
        if (coupon == null || productAmount == null) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal threshold = coupon.getThreshold() == null ? BigDecimal.ZERO : coupon.getThreshold();
        if (productAmount.compareTo(threshold) < 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        BigDecimal discount;
        if (BizStatus.DISCOUNT.equals(coupon.getType()) && coupon.getDiscount() != null) {
            discount = productAmount.multiply(BigDecimal.ONE.subtract(coupon.getDiscount()));
            if (coupon.getMaxDiscount() != null && coupon.getMaxDiscount().signum() > 0) {
                discount = discount.min(coupon.getMaxDiscount());
            }
        } else {
            discount = coupon.getAmount() == null ? BigDecimal.ZERO : coupon.getAmount();
        }
        discount = discount.min(productAmount);
        return AppUtil.money(discount);
    }

    public Map<Long, Merchant> merchantMap(List<Coupon> coupons) {
        List<Long> ids = coupons.stream().map(Coupon::getMerchantId).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, Merchant> map = new HashMap<>();
        merchantMapper.selectBatchIds(ids).forEach(m -> map.put(m.getId(), m));
        return map;
    }
}

package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuedian.common.AppUtil;
import com.yuedian.common.BizException;
import com.yuedian.common.BizStatus;
import com.yuedian.dto.Requests;
import com.yuedian.entity.CartItem;
import com.yuedian.entity.Merchant;
import com.yuedian.entity.Product;
import com.yuedian.entity.ProductAddon;
import com.yuedian.entity.ProductSpecGroup;
import com.yuedian.entity.ProductSpecOption;
import com.yuedian.mapper.CartItemMapper;
import com.yuedian.mapper.MerchantMapper;
import com.yuedian.mapper.ProductAddonMapper;
import com.yuedian.mapper.ProductMapper;
import com.yuedian.mapper.ProductSpecGroupMapper;
import com.yuedian.mapper.ProductSpecOptionMapper;
import com.yuedian.security.UserContext;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartItemMapper cartMapper;
    private final ProductMapper productMapper;
    private final MerchantMapper merchantMapper;
    private final ProductSpecGroupMapper specGroupMapper;
    private final ProductSpecOptionMapper specOptionMapper;
    private final ProductAddonMapper addonMapper;

    @Transactional
    public Views.Cart add(Requests.CartAdd request) {
        Long userId = UserContext.userId();
        Product product = productMapper.selectById(request.productId());
        if (product == null || !BizStatus.ON.equals(product.getStatus())) {
            throw new BizException("商品已下架");
        }
        Merchant merchant = merchantMapper.selectById(product.getMerchantId());
        if (merchant == null || !BizStatus.APPROVED.equals(merchant.getStatus())) {
            throw new BizException("店铺暂未营业");
        }
        List<CartItem> existingItems = cartMapper.selectList(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId));
        if (existingItems.stream().anyMatch(item -> !Objects.equals(item.getMerchantId(), product.getMerchantId()))) {
            throw new BizException("购物车中已有其他店铺的商品，请先清空购物车");
        }

        List<Long> specIds = request.specOptionIds() == null ? List.of() : request.specOptionIds().stream()
                .filter(Objects::nonNull).distinct().toList();
        List<Long> addonIds = request.addonIds() == null ? List.of() : request.addonIds().stream()
                .filter(Objects::nonNull).distinct().toList();

        List<ProductSpecGroup> groups = specGroupMapper.selectList(Wrappers.<ProductSpecGroup>lambdaQuery()
                .eq(ProductSpecGroup::getProductId, product.getId())
                .orderByAsc(ProductSpecGroup::getSort)
                .orderByAsc(ProductSpecGroup::getId));
        List<Long> groupIds = groups.stream().map(ProductSpecGroup::getId).toList();
        List<ProductSpecOption> options = groupIds.isEmpty() ? List.of()
                : specOptionMapper.selectList(Wrappers.<ProductSpecOption>lambdaQuery()
                .in(ProductSpecOption::getGroupId, groupIds)
                .orderByAsc(ProductSpecOption::getSort)
                .orderByAsc(ProductSpecOption::getId));
        Map<Long, ProductSpecOption> optionMap = options.stream()
                .collect(Collectors.toMap(ProductSpecOption::getId, Function.identity()));
        Map<Long, ProductSpecGroup> groupMap = groups.stream()
                .collect(Collectors.toMap(ProductSpecGroup::getId, Function.identity()));
        for (Long optionId : specIds) {
            if (!optionMap.containsKey(optionId)) {
                throw new BizException("所选规格不属于该商品");
            }
        }
        for (ProductSpecGroup group : groups) {
            long selected = specIds.stream()
                    .filter(id -> Objects.equals(optionMap.get(id).getGroupId(), group.getId()))
                    .count();
            if (Integer.valueOf(1).equals(group.getRequiredFlag()) && selected == 0) {
                throw new BizException("请选择「" + group.getName() + "」");
            }
            if (!Integer.valueOf(1).equals(group.getMultipleFlag()) && selected > 1) {
                throw new BizException("「" + group.getName() + "」只能选择一项");
            }
        }

        List<ProductAddon> addons = addonMapper.selectList(Wrappers.<ProductAddon>lambdaQuery()
                .eq(ProductAddon::getProductId, product.getId())
                .eq(ProductAddon::getStatus, BizStatus.ON));
        Map<Long, ProductAddon> addonMap = addons.stream()
                .collect(Collectors.toMap(ProductAddon::getId, Function.identity()));
        for (Long addonId : addonIds) {
            if (!addonMap.containsKey(addonId)) {
                throw new BizException("所选小料不属于该商品");
            }
        }

        BigDecimal unitPrice = product.getPrice();
        for (Long id : specIds) {
            unitPrice = unitPrice.add(AppUtil.money(optionMap.get(id).getPriceDelta()));
        }
        for (Long id : addonIds) {
            unitPrice = unitPrice.add(AppUtil.money(addonMap.get(id).getPrice()));
        }
        unitPrice = AppUtil.money(unitPrice);

        List<ProductSpecOption> selectedOptions = new ArrayList<>(specIds.stream().map(optionMap::get).toList());
        selectedOptions.sort(Comparator
                .comparing((ProductSpecOption option) -> groupMap.get(option.getGroupId()).getSort())
                .thenComparing(ProductSpecOption::getSort));
        String specText = selectedOptions.stream().map(ProductSpecOption::getName).collect(Collectors.joining(" / "));
        String addonText = addonIds.stream().map(addonMap::get).map(ProductAddon::getName)
                .collect(Collectors.joining("、"));
        String configKey = configKey(specIds, addonIds);

        CartItem item = cartMapper.selectOne(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getProductId, product.getId())
                .eq(CartItem::getConfigKey, configKey)
                .last("limit 1"));
        if (item == null) {
            item = new CartItem();
            item.setUserId(userId);
            item.setMerchantId(product.getMerchantId());
            item.setProductId(product.getId());
            item.setSpecOptionIds(join(specIds));
            item.setAddonIds(join(addonIds));
            item.setSpecText(specText);
            item.setAddonText(addonText);
            item.setUnitPrice(unitPrice);
            item.setQuantity(Math.min(request.quantity(), 99));
            item.setConfigKey(configKey);
            cartMapper.insert(item);
        } else {
            item.setQuantity(Math.min(99, item.getQuantity() + request.quantity()));
            item.setUnitPrice(unitPrice);
            cartMapper.updateById(item);
        }
        return list(product.getMerchantId());
    }

    public Views.Cart list(Long merchantId) {
        Long userId = UserContext.userId();
        List<CartItem> items;
        if (merchantId == null) {
            items = cartMapper.selectList(Wrappers.<CartItem>lambdaQuery()
                    .eq(CartItem::getUserId, userId)
                    .orderByAsc(CartItem::getCreatedAt));
        } else {
            items = cartMapper.selectList(Wrappers.<CartItem>lambdaQuery()
                    .eq(CartItem::getUserId, userId)
                    .eq(CartItem::getMerchantId, merchantId)
                    .orderByAsc(CartItem::getCreatedAt));
        }
        if (items.isEmpty()) {
            return emptyCart(merchantId);
        }
        Merchant merchant = merchantMapper.selectById(items.get(0).getMerchantId());
        if (merchant == null) {
            return emptyCart(merchantId);
        }
        return buildCart(merchant, items);
    }

    public Views.Cart updateQuantity(Long itemId, int quantity) {
        CartItem item = requireOwned(itemId);
        item.setQuantity(Math.min(99, Math.max(1, quantity)));
        cartMapper.updateById(item);
        return list(item.getMerchantId());
    }

    public Views.Cart remove(Long itemId) {
        CartItem item = requireOwned(itemId);
        cartMapper.deleteById(itemId);
        return list(item.getMerchantId());
    }

    public void clear(Long merchantId) {
        var query = Wrappers.<CartItem>lambdaQuery().eq(CartItem::getUserId, UserContext.userId());
        if (merchantId != null) {
            query.eq(CartItem::getMerchantId, merchantId);
        }
        cartMapper.delete(query);
    }

    public List<CartItem> itemsForOrder(Long userId, Long merchantId) {
        return cartMapper.selectList(Wrappers.<CartItem>lambdaQuery()
                .eq(CartItem::getUserId, userId)
                .eq(CartItem::getMerchantId, merchantId)
                .orderByAsc(CartItem::getCreatedAt));
    }

    public Views.Cart buildCart(Merchant merchant, List<CartItem> items) {
        Map<Long, Product> products = productMap(items);
        List<Views.CartLine> lines = new ArrayList<>();
        BigDecimal productAmount = BigDecimal.ZERO;
        int quantity = 0;
        for (CartItem item : items) {
            Product product = products.get(item.getProductId());
            if (product == null) {
                continue;
            }
            BigDecimal total = AppUtil.money(item.getUnitPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
            productAmount = productAmount.add(total);
            quantity += item.getQuantity();
            lines.add(new Views.CartLine(item.getId(), product.getId(), product.getName(), product.getImage(),
                    item.getSpecText(), item.getAddonText(), AppUtil.money(item.getUnitPrice()),
                    item.getQuantity(), total, parseIds(item.getSpecOptionIds()), parseIds(item.getAddonIds())));
        }
        productAmount = AppUtil.money(productAmount);
        BigDecimal packingFee = AppUtil.money(merchant.getPackingFee());
        BigDecimal deliveryFee = AppUtil.money(merchant.getDeliveryFee());
        BigDecimal minOrder = AppUtil.money(merchant.getMinOrderAmount());
        BigDecimal gap = minOrder.subtract(productAmount).max(BigDecimal.ZERO);
        return new Views.Cart(merchant.getId(), Views.MerchantCard.from(merchant), lines, quantity,
                productAmount, packingFee, deliveryFee,
                AppUtil.money(productAmount.add(packingFee).add(deliveryFee)), minOrder,
                !lines.isEmpty() && gap.signum() == 0, AppUtil.money(gap));
    }

    public Views.Cart emptyCart(Long merchantId) {
        return new Views.Cart(merchantId, null, List.of(), 0, AppUtil.money(0), AppUtil.money(0),
                AppUtil.money(0), AppUtil.money(0), AppUtil.money(0), false, AppUtil.money(0));
    }

    public Map<Long, Product> productMap(List<CartItem> items) {
        List<Long> ids = items.stream().map(CartItem::getProductId).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, Product> map = new HashMap<>();
        productMapper.selectBatchIds(ids).forEach(p -> map.put(p.getId(), p));
        return map;
    }

    private CartItem requireOwned(Long itemId) {
        CartItem item = cartMapper.selectById(itemId);
        if (item == null || !Objects.equals(item.getUserId(), UserContext.userId())) {
            throw BizException.notFound("购物车商品不存在");
        }
        return item;
    }

    private String configKey(List<Long> specIds, List<Long> addonIds) {
        String value = specIds.stream().sorted().map(String::valueOf).collect(Collectors.joining(","))
                + "|" + addonIds.stream().sorted().map(String::valueOf).collect(Collectors.joining(","));
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8))).substring(0, 40);
        } catch (Exception e) {
            return Integer.toHexString(value.hashCode());
        }
    }

    public static String join(List<Long> ids) {
        return ids == null ? "" : ids.stream().map(String::valueOf).collect(Collectors.joining(","));
    }

    public static List<Long> parseIds(String csv) {
        if (csv == null || csv.isBlank()) {
            return List.of();
        }
        List<Long> ids = new ArrayList<>();
        for (String part : csv.split(",")) {
            if (!part.isBlank()) {
                try {
                    ids.add(Long.valueOf(part.trim()));
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return ids;
    }
}

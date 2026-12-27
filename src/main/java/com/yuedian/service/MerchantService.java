package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuedian.common.AppUtil;
import com.yuedian.common.BizException;
import com.yuedian.common.BizStatus;
import com.yuedian.common.PageResult;
import com.yuedian.dto.Requests;
import com.yuedian.entity.AppUser;
import com.yuedian.entity.Coupon;
import com.yuedian.entity.Merchant;
import com.yuedian.entity.MerchantCategory;
import com.yuedian.entity.Product;
import com.yuedian.entity.ProductAddon;
import com.yuedian.entity.ProductSpecGroup;
import com.yuedian.entity.ProductSpecOption;
import com.yuedian.mapper.AppUserMapper;
import com.yuedian.mapper.CouponMapper;
import com.yuedian.mapper.MerchantCategoryMapper;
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
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class MerchantService {

    private final MerchantMapper merchantMapper;
    private final MerchantCategoryMapper categoryMapper;
    private final ProductMapper productMapper;
    private final ProductSpecGroupMapper specGroupMapper;
    private final ProductSpecOptionMapper specOptionMapper;
    private final ProductAddonMapper addonMapper;
    private final CouponMapper couponMapper;
    private final AppUserMapper userMapper;
    private final PublicService publicService;
    private final OrderService orderService;

    public Merchant currentMerchant() {
        Merchant merchant = merchantMapper.selectOne(Wrappers.<Merchant>lambdaQuery()
                .eq(Merchant::getAccountId, UserContext.userId()).last("limit 1"));
        if (merchant == null) {
            throw BizException.forbidden("当前账号没有商家档案");
        }
        return merchant;
    }

    public Merchant requireApprovedMerchant() {
        Merchant merchant = currentMerchant();
        if (!BizStatus.APPROVED.equals(merchant.getStatus())) {
            throw BizException.forbidden("店铺尚未通过审核，暂时不能使用该功能");
        }
        return merchant;
    }

    public Views.MerchantProfile profile() {
        Merchant merchant = currentMerchant();
        AppUser account = userMapper.selectById(UserContext.userId());
        return new Views.MerchantProfile(merchant, new Views.UserInfo(account.getId(), account.getUsername(),
                account.getNickname(), account.getPhone(), account.getAvatar(), account.getRole(), account.getStatus()));
    }

    public Merchant updateProfile(Requests.MerchantProfile request) {
        Merchant merchant = currentMerchant();
        merchant.setShopName(request.shopName().trim());
        merchant.setLogo(request.logo());
        merchant.setCover(request.cover());
        merchant.setDescription(request.description());
        merchant.setContactName(request.contactName());
        merchant.setContactPhone(request.contactPhone());
        merchant.setProvince(request.province());
        merchant.setCity(request.city());
        merchant.setDistrict(request.district());
        merchant.setAddress(request.address());
        if (request.latitude() != null && request.longitude() != null) {
            merchant.setLatitude(request.latitude());
            merchant.setLongitude(request.longitude());
        }
        merchant.setBusinessLicense(request.businessLicense());
        merchant.setNotice(request.notice());
        merchant.setBusinessHours(request.businessHours());
        merchant.setDeliveryFee(AppUtil.money(request.deliveryFee()));
        merchant.setMinOrderAmount(AppUtil.money(request.minOrderAmount()));
        merchant.setPackingFee(AppUtil.money(request.packingFee()));
        merchantMapper.updateById(merchant);
        return merchant;
    }

    public Merchant submitProfile() {
        Merchant merchant = currentMerchant();
        if (!StringUtils.hasText(merchant.getShopName()) || !StringUtils.hasText(merchant.getLogo())
                || !StringUtils.hasText(merchant.getCover()) || !StringUtils.hasText(merchant.getAddress())
                || !StringUtils.hasText(merchant.getContactName()) || !StringUtils.hasText(merchant.getContactPhone())) {
            throw new BizException("店铺名称、Logo、门头图、联系人和地址均为必填项");
        }
        if (BizStatus.APPROVED.equals(merchant.getStatus())) {
            throw new BizException("店铺已通过审核，无需重复提交");
        }
        merchant.setStatus(BizStatus.PENDING);
        merchant.setRejectReason(null);
        merchantMapper.updateById(merchant);
        return merchant;
    }

    public List<MerchantCategory> categories() {
        Merchant merchant = currentMerchant();
        return categoryMapper.selectList(Wrappers.<MerchantCategory>lambdaQuery()
                .eq(MerchantCategory::getMerchantId, merchant.getId())
                .orderByAsc(MerchantCategory::getSort)
                .orderByAsc(MerchantCategory::getId));
    }

    public MerchantCategory createCategory(Requests.Category request) {
        Merchant merchant = requireApprovedMerchant();
        MerchantCategory category = new MerchantCategory();
        category.setMerchantId(merchant.getId());
        category.setName(request.name().trim());
        category.setSort(request.sort() == null ? 0 : request.sort());
        category.setStatus(BizStatus.ON);
        categoryMapper.insert(category);
        return category;
    }

    public MerchantCategory updateCategory(Long id, Requests.Category request) {
        Merchant merchant = currentMerchant();
        MerchantCategory category = requireCategory(merchant.getId(), id);
        category.setName(request.name().trim());
        category.setSort(request.sort() == null ? category.getSort() : request.sort());
        category.setStatus(StringUtils.hasText(request.status()) ? request.status().toUpperCase(Locale.ROOT) : category.getStatus());
        categoryMapper.updateById(category);
        return category;
    }

    public void deleteCategory(Long id) {
        Merchant merchant = currentMerchant();
        requireCategory(merchant.getId(), id);
        Long productCount = productMapper.selectCount(Wrappers.<Product>lambdaQuery()
                .eq(Product::getMerchantId, merchant.getId())
                .eq(Product::getCategoryId, id));
        if (productCount > 0) {
            throw new BizException("该分类下还有商品，请先移动或删除商品");
        }
        categoryMapper.deleteById(id);
    }

    public List<Views.ProductCard> products(String keyword) {
        Merchant merchant = currentMerchant();
        var query = Wrappers.<Product>lambdaQuery()
                .eq(Product::getMerchantId, merchant.getId())
                .orderByAsc(Product::getSort)
                .orderByDesc(Product::getCreatedAt);
        if (StringUtils.hasText(keyword)) {
            query.like(Product::getName, keyword.trim());
        }
        return publicService.productCards(productMapper.selectList(query));
    }

    public Views.ProductCard product(Long productId) {
        Merchant merchant = currentMerchant();
        Product product = requireProduct(merchant.getId(), productId);
        return publicService.productCards(List.of(product)).get(0);
    }

    @Transactional
    public Views.ProductCard saveProduct(Long productId, Requests.ProductSave request) {
        Merchant merchant = requireApprovedMerchant();
        MerchantCategory category = requireCategory(merchant.getId(), request.categoryId());
        Product product = productId == null ? new Product() : requireProduct(merchant.getId(), productId);
        product.setMerchantId(merchant.getId());
        product.setCategoryId(category.getId());
        product.setName(request.name().trim());
        product.setImage(request.image());
        product.setDescription(request.description());
        product.setPrice(AppUtil.money(request.price()));
        product.setOriginalPrice(request.originalPrice() == null ? null : AppUtil.money(request.originalPrice()));
        product.setStock(request.stock() == null ? 999 : Math.max(0, request.stock()));
        product.setStatus(StringUtils.hasText(request.status()) ? request.status().toUpperCase(Locale.ROOT) : BizStatus.ON);
        product.setSort(request.sort() == null ? 0 : request.sort());
        if (productId == null) {
            product.setSales(0);
            productMapper.insert(product);
        } else {
            productMapper.updateById(product);
            specGroupMapper.delete(Wrappers.<ProductSpecGroup>lambdaQuery()
                    .eq(ProductSpecGroup::getProductId, productId));
            addonMapper.delete(Wrappers.<ProductAddon>lambdaQuery()
                    .eq(ProductAddon::getProductId, productId));
        }
        saveSpecs(product.getId(), request.specGroups());
        saveAddons(product.getId(), request.addons());
        return publicService.productCards(List.of(product)).get(0);
    }

    public Product toggleProduct(Long productId, String status) {
        Merchant merchant = currentMerchant();
        Product product = requireProduct(merchant.getId(), productId);
        String normalized = status == null ? "" : status.toUpperCase(Locale.ROOT);
        if (!BizStatus.ON.equals(normalized) && !BizStatus.OFF.equals(normalized)) {
            throw new BizException("商品状态不正确");
        }
        product.setStatus(normalized);
        productMapper.updateById(product);
        return product;
    }

    @Transactional
    public void deleteProduct(Long productId) {
        Merchant merchant = currentMerchant();
        requireProduct(merchant.getId(), productId);
        List<ProductSpecGroup> groups = specGroupMapper.selectList(Wrappers.<ProductSpecGroup>lambdaQuery()
                .eq(ProductSpecGroup::getProductId, productId));
        if (!groups.isEmpty()) {
            specOptionMapper.delete(Wrappers.<ProductSpecOption>lambdaQuery()
                    .in(ProductSpecOption::getGroupId, groups.stream().map(ProductSpecGroup::getId).toList()));
        }
        specGroupMapper.delete(Wrappers.<ProductSpecGroup>lambdaQuery()
                .eq(ProductSpecGroup::getProductId, productId));
        addonMapper.delete(Wrappers.<ProductAddon>lambdaQuery()
                .eq(ProductAddon::getProductId, productId));
        productMapper.deleteById(productId);
    }

    public List<Views.CouponInfo> coupons() {
        Merchant merchant = currentMerchant();
        return couponMapper.selectList(Wrappers.<Coupon>lambdaQuery()
                        .eq(Coupon::getMerchantId, merchant.getId())
                        .orderByDesc(Coupon::getCreatedAt))
                .stream().map(c -> publicService.toCouponInfo(c, merchant.getShopName(), false, null)).toList();
    }

    public Coupon saveCoupon(Long couponId, Requests.CouponSave request) {
        Merchant merchant = requireApprovedMerchant();
        String type = request.type().toUpperCase(Locale.ROOT);
        if (!BizStatus.CASH.equals(type) && !BizStatus.DISCOUNT.equals(type)) {
            throw new BizException("优惠券类型仅支持满减或折扣");
        }
        BigDecimal threshold = AppUtil.money(request.threshold());
        if (BizStatus.CASH.equals(type) && (request.amount() == null || request.amount().signum() <= 0)) {
            throw new BizException("请填写正确的优惠金额");
        }
        if (BizStatus.DISCOUNT.equals(type)) {
            if (request.discount() == null || request.discount().compareTo(BigDecimal.ZERO) <= 0
                    || request.discount().compareTo(BigDecimal.ONE) >= 0) {
                throw new BizException("折扣需填写 0-1 之间的小数，例如 0.85 表示 8.5 折");
            }
        }
        LocalDateTime start = AppUtil.parseDateTime(request.startTime());
        LocalDateTime end = AppUtil.parseDateTime(request.endTime());
        if (start != null && end != null && !end.isAfter(start)) {
            throw new BizException("优惠券结束时间必须晚于开始时间");
        }
        Coupon coupon = couponId == null ? new Coupon() : requireCoupon(merchant.getId(), couponId);
        coupon.setMerchantId(merchant.getId());
        coupon.setName(request.name().trim());
        coupon.setType(type);
        coupon.setThreshold(threshold);
        coupon.setAmount(BizStatus.CASH.equals(type) ? AppUtil.money(request.amount()) : BigDecimal.ZERO);
        coupon.setDiscount(BizStatus.DISCOUNT.equals(type) ? request.discount() : null);
        coupon.setMaxDiscount(request.maxDiscount() == null ? null : AppUtil.money(request.maxDiscount()));
        coupon.setTotal(request.total());
        coupon.setStartTime(start);
        coupon.setEndTime(end);
        coupon.setValidDays(request.validDays());
        coupon.setPerLimit(request.perLimit() == null ? 1 : request.perLimit());
        coupon.setStatus(StringUtils.hasText(request.status()) ? request.status().toUpperCase(Locale.ROOT) : BizStatus.ON);
        coupon.setDescription(request.description());
        if (!StringUtils.hasText(coupon.getShareCode())) {
            coupon.setShareCode(uniqueShareCode());
        }
        if (couponId == null) {
            coupon.setReceived(0);
            coupon.setUsed(0);
            couponMapper.insert(coupon);
        } else {
            couponMapper.updateById(coupon);
        }
        return coupon;
    }

    public void stopCoupon(Long couponId) {
        Merchant merchant = currentMerchant();
        Coupon coupon = requireCoupon(merchant.getId(), couponId);
        coupon.setStatus(BizStatus.OFF);
        couponMapper.updateById(coupon);
    }

    public PageResult<Views.Order> orders(String status, long page, long size) {
        return orderService.merchantOrders(currentMerchant().getId(), status, page, size);
    }

    public Views.Order order(String orderNo) {
        return orderService.merchantOrder(currentMerchant().getId(), orderNo);
    }

    public Views.Order orderAction(String orderNo, String action) {
        return orderService.merchantAction(currentMerchant().getId(), orderNo, action);
    }

    public Views.Dashboard dashboard() {
        return orderService.merchantDashboard(currentMerchant().getId());
    }

    private MerchantCategory requireCategory(Long merchantId, Long categoryId) {
        MerchantCategory category = categoryMapper.selectById(categoryId);
        if (category == null || !Objects.equals(category.getMerchantId(), merchantId)) {
            throw BizException.notFound("分类不存在");
        }
        return category;
    }

    private Product requireProduct(Long merchantId, Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null || !Objects.equals(product.getMerchantId(), merchantId)) {
            throw BizException.notFound("商品不存在");
        }
        return product;
    }

    private Coupon requireCoupon(Long merchantId, Long couponId) {
        Coupon coupon = couponMapper.selectById(couponId);
        if (coupon == null || !Objects.equals(coupon.getMerchantId(), merchantId)) {
            throw BizException.notFound("优惠券不存在");
        }
        return coupon;
    }

    private void saveSpecs(Long productId, List<Requests.SpecGroupInput> groups) {
        if (groups == null) {
            return;
        }
        int groupSort = 0;
        for (Requests.SpecGroupInput input : groups) {
            ProductSpecGroup group = new ProductSpecGroup();
            group.setProductId(productId);
            group.setName(input.name().trim());
            group.setRequiredFlag(Boolean.FALSE.equals(input.required()) ? 0 : 1);
            group.setMultipleFlag(Boolean.TRUE.equals(input.multiple()) ? 1 : 0);
            group.setSort(groupSort++);
            specGroupMapper.insert(group);
            int optionSort = 0;
            for (Requests.SpecOptionInput optionInput : input.options()) {
                ProductSpecOption option = new ProductSpecOption();
                option.setGroupId(group.getId());
                option.setName(optionInput.name().trim());
                option.setPriceDelta(AppUtil.money(optionInput.priceDelta()));
                option.setDefaultFlag(Boolean.TRUE.equals(optionInput.isDefault()) ? 1 : 0);
                option.setSort(optionSort++);
                specOptionMapper.insert(option);
            }
        }
    }

    private void saveAddons(Long productId, List<Requests.AddonInput> addons) {
        if (addons == null) {
            return;
        }
        int sort = 0;
        for (Requests.AddonInput input : addons) {
            ProductAddon addon = new ProductAddon();
            addon.setProductId(productId);
            addon.setName(input.name().trim());
            addon.setPrice(AppUtil.money(input.price()));
            addon.setSort(sort++);
            addon.setStatus(BizStatus.ON);
            addonMapper.insert(addon);
        }
    }

    private String uniqueShareCode() {
        for (int i = 0; i < 10; i++) {
            String code = AppUtil.randomShareCode();
            Long count = couponMapper.selectCount(Wrappers.<Coupon>lambdaQuery().eq(Coupon::getShareCode, code));
            if (count == 0) {
                return code;
            }
        }
        return AppUtil.randomShareCode() + System.currentTimeMillis() % 100;
    }
}

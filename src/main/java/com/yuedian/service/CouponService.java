package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuedian.common.AppUtil;
import com.yuedian.common.BizException;
import com.yuedian.common.BizStatus;
import com.yuedian.entity.Coupon;
import com.yuedian.entity.Merchant;
import com.yuedian.entity.UserCoupon;
import com.yuedian.mapper.CouponMapper;
import com.yuedian.mapper.MerchantMapper;
import com.yuedian.mapper.UserCouponMapper;
import com.yuedian.security.CacheService;
import com.yuedian.security.UserContext;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CouponService {

    private final CouponMapper couponMapper;
    private final UserCouponMapper userCouponMapper;
    private final MerchantMapper merchantMapper;
    private final PublicService publicService;
    private final CacheService cacheService;

    public Views.ShareCoupon share(String shareCode) {
        Views.ShareCoupon share = publicService.shareCoupon(shareCode);
        UserCoupon owned = findOwned(UserContext.userId(), share.coupon().id());
        return new Views.ShareCoupon(share.coupon(), share.merchant(), owned != null);
    }

    @Transactional
    public Views.CouponInfo claim(String shareCode) {
        Long userId = UserContext.userId();
        Coupon coupon = couponMapper.selectOne(Wrappers.<Coupon>lambdaQuery()
                .eq(Coupon::getShareCode, shareCode).last("limit 1"));
        if (coupon == null) {
            throw BizException.notFound("优惠券不存在");
        }
        if (!publicService.isCouponActive(coupon)) {
            throw new BizException("这张优惠券已经过期或停止发放");
        }
        UserCoupon existing = findOwned(userId, coupon.getId());
        if (existing != null) {
            Merchant merchant = merchantMapper.selectById(coupon.getMerchantId());
            return publicService.toCouponInfo(coupon, merchant == null ? "" : merchant.getShopName(), true, null);
        }
        String lockKey = "coupon:claim:" + userId + ":" + coupon.getId();
        if (!cacheService.setIfAbsent(lockKey, Duration.ofSeconds(5))) {
            throw new BizException("领取太频繁，请稍后再试");
        }
        int received = coupon.getReceived() == null ? 0 : coupon.getReceived();
        int total = coupon.getTotal() == null ? 0 : coupon.getTotal();
        if (received >= total) {
            throw new BizException("优惠券已被领完啦");
        }
        UserCoupon userCoupon = new UserCoupon();
        userCoupon.setCouponId(coupon.getId());
        userCoupon.setUserId(userId);
        userCoupon.setStatus(BizStatus.UNUSED);
        userCoupon.setExpireTime(expireTime(coupon));
        userCouponMapper.insert(userCoupon);
        coupon.setReceived(received + 1);
        couponMapper.updateById(coupon);
        Merchant merchant = merchantMapper.selectById(coupon.getMerchantId());
        return publicService.toCouponInfo(coupon, merchant == null ? "" : merchant.getShopName(), true, null);
    }

    public List<Views.CouponInfo> mine(Long merchantId) {
        Long userId = UserContext.userId();
        List<UserCoupon> owned = userCouponMapper.selectList(Wrappers.<UserCoupon>lambdaQuery()
                .eq(UserCoupon::getUserId, userId)
                .orderByDesc(UserCoupon::getCreatedAt));
        if (owned.isEmpty()) {
            return List.of();
        }
        Map<Long, Coupon> coupons = new HashMap<>();
        couponMapper.selectBatchIds(owned.stream().map(UserCoupon::getCouponId).distinct().toList())
                .forEach(c -> coupons.put(c.getId(), c));
        Map<Long, Merchant> merchants = new HashMap<>();
        merchantMapper.selectBatchIds(coupons.values().stream().map(Coupon::getMerchantId).distinct().toList())
                .forEach(m -> merchants.put(m.getId(), m));
        LocalDateTime now = LocalDateTime.now();
        List<Views.CouponInfo> result = new ArrayList<>();
        for (UserCoupon item : owned) {
            Coupon coupon = coupons.get(item.getCouponId());
            if (coupon == null) {
                continue;
            }
            if (merchantId != null && !Objects.equals(coupon.getMerchantId(), merchantId)) {
                continue;
            }
            if (BizStatus.UNUSED.equals(item.getStatus())
                    && item.getExpireTime() != null && item.getExpireTime().isBefore(now)) {
                item.setStatus(BizStatus.EXPIRED);
                userCouponMapper.updateById(item);
            }
            Merchant merchant = merchants.get(coupon.getMerchantId());
            boolean usable = BizStatus.UNUSED.equals(item.getStatus()) && publicService.isCouponActive(coupon);
            String reason;
            if (BizStatus.USED.equals(item.getStatus())) {
                reason = "已使用";
            } else if (BizStatus.LOCKED.equals(item.getStatus())) {
                reason = "使用中";
            } else if (BizStatus.EXPIRED.equals(item.getStatus())) {
                reason = "已过期";
            } else if (!publicService.isCouponActive(coupon)) {
                reason = "活动已结束";
            } else {
                reason = usable ? null : "已失效";
            }
            Views.CouponInfo info = publicService.toCouponInfo(coupon,
                    merchant == null ? "" : merchant.getShopName(), true, reason);
            info = new Views.CouponInfo(info.id(), info.merchantId(), info.merchantName(), info.name(),
                    info.type(), info.threshold(), info.amount(), info.discount(), info.maxDiscount(),
                    info.remaining(), info.total(), info.validDays(), info.startTime(), info.endTime(),
                    info.description(), info.shareCode(), true, usable, reason, item.getId());
            result.add(info);
        }
        result.sort(Comparator.comparing((Views.CouponInfo c) -> c.applicable()).reversed()
                .thenComparing(Views.CouponInfo::endTime, Comparator.nullsLast(Comparator.naturalOrder())));
        return result;
    }

    public List<Views.CouponInfo> available(Long userId, Long merchantId, BigDecimal productAmount) {
        List<UserCoupon> owned = userCouponMapper.selectList(Wrappers.<UserCoupon>lambdaQuery()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getStatus, BizStatus.UNUSED));
        if (owned.isEmpty()) {
            return List.of();
        }
        List<Long> couponIds = owned.stream().map(UserCoupon::getCouponId).distinct().toList();
        Map<Long, Coupon> couponMap = couponMapper.selectBatchIds(couponIds).stream()
                .collect(Collectors.toMap(Coupon::getId, Function.identity()));
        Merchant merchant = merchantMapper.selectById(merchantId);
        List<Views.CouponInfo> result = new ArrayList<>();
        LocalDateTime now = LocalDateTime.now();
        for (UserCoupon item : owned) {
            Coupon coupon = couponMap.get(item.getCouponId());
            if (coupon == null || !Objects.equals(coupon.getMerchantId(), merchantId)) {
                continue;
            }
            boolean active = publicService.isCouponActive(coupon);
            boolean notExpired = item.getExpireTime() == null || item.getExpireTime().isAfter(now);
            boolean thresholdOk = productAmount.compareTo(coupon.getThreshold() == null
                    ? BigDecimal.ZERO : coupon.getThreshold()) >= 0;
            String reason = null;
            if (!active) {
                reason = "活动已结束";
            } else if (!notExpired) {
                reason = "已过期";
            } else if (!thresholdOk) {
                reason = "还差 ¥" + AppUtil.money(coupon.getThreshold().subtract(productAmount)) + " 可用";
            }
            Views.CouponInfo base = publicService.toCouponInfo(coupon,
                    merchant == null ? "" : merchant.getShopName(), true, reason);
            result.add(new Views.CouponInfo(base.id(), base.merchantId(), base.merchantName(), base.name(),
                    base.type(), base.threshold(), base.amount(), base.discount(), base.maxDiscount(),
                    base.remaining(), base.total(), base.validDays(), base.startTime(), base.endTime(), base.description(),
                    base.shareCode(), true, active && notExpired && thresholdOk, reason, item.getId()));
        }
        result.sort(Comparator.comparing(Views.CouponInfo::applicable).reversed()
                .thenComparing(Views.CouponInfo::amount, Comparator.reverseOrder())
                .thenComparing(Views.CouponInfo::threshold));
        return result;
    }

    public UserCoupon requireUsable(Long userId, Long userCouponId, Long merchantId, BigDecimal productAmount) {
        UserCoupon userCoupon = userCouponMapper.selectById(userCouponId);
        if (userCoupon == null || !Objects.equals(userCoupon.getUserId(), userId)) {
            throw BizException.notFound("优惠券不存在");
        }
        if (!BizStatus.UNUSED.equals(userCoupon.getStatus())) {
            throw new BizException("这张优惠券不可用");
        }
        Coupon coupon = couponMapper.selectById(userCoupon.getCouponId());
        if (coupon == null || !Objects.equals(coupon.getMerchantId(), merchantId)) {
            throw new BizException("该优惠券不适用于当前店铺");
        }
        if (!publicService.isCouponActive(coupon)) {
            throw new BizException("优惠券活动已结束");
        }
        if (userCoupon.getExpireTime() != null && userCoupon.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BizException("优惠券已过期");
        }
        BigDecimal threshold = coupon.getThreshold() == null ? BigDecimal.ZERO : coupon.getThreshold();
        if (productAmount.compareTo(threshold) < 0) {
            throw new BizException("未达到优惠券使用门槛");
        }
        return userCoupon;
    }

    public Coupon couponOf(UserCoupon userCoupon) {
        return couponMapper.selectById(userCoupon.getCouponId());
    }

    public void lock(UserCoupon userCoupon, Long orderId) {
        userCoupon.setStatus(BizStatus.LOCKED);
        userCoupon.setOrderId(orderId);
        userCouponMapper.updateById(userCoupon);
    }

    public void markUsed(UserCoupon userCoupon) {
        userCoupon.setStatus(BizStatus.USED);
        userCoupon.setUsedTime(LocalDateTime.now());
        userCouponMapper.updateById(userCoupon);
        Coupon coupon = couponMapper.selectById(userCoupon.getCouponId());
        if (coupon != null) {
            coupon.setUsed((coupon.getUsed() == null ? 0 : coupon.getUsed()) + 1);
            couponMapper.updateById(coupon);
        }
    }

    public void release(UserCoupon userCoupon) {
        if (userCoupon == null) {
            return;
        }
        if (BizStatus.USED.equals(userCoupon.getStatus())) {
            Coupon coupon = couponMapper.selectById(userCoupon.getCouponId());
            if (coupon != null && coupon.getUsed() != null && coupon.getUsed() > 0) {
                coupon.setUsed(coupon.getUsed() - 1);
                couponMapper.updateById(coupon);
            }
        }
        userCouponMapper.update(null, Wrappers.<UserCoupon>lambdaUpdate()
                .eq(UserCoupon::getId, userCoupon.getId())
                .set(UserCoupon::getStatus, BizStatus.UNUSED)
                .set(UserCoupon::getOrderId, null));
    }

    public UserCoupon findByUserCouponId(Long userCouponId) {
        return userCouponId == null ? null : userCouponMapper.selectById(userCouponId);
    }

    public long countByMerchant(Long merchantId) {
        return couponMapper.selectCount(Wrappers.<Coupon>lambdaQuery()
                .eq(Coupon::getMerchantId, merchantId)
                .eq(Coupon::getStatus, BizStatus.ON));
    }

    public UserCoupon findOwned(Long userId, Long couponId) {
        return userCouponMapper.selectOne(Wrappers.<UserCoupon>lambdaQuery()
                .eq(UserCoupon::getUserId, userId)
                .eq(UserCoupon::getCouponId, couponId)
                .last("limit 1"));
    }

    private LocalDateTime expireTime(Coupon coupon) {
        LocalDateTime now = LocalDateTime.now();
        if (coupon.getValidDays() != null && coupon.getValidDays() > 0) {
            return now.plusDays(coupon.getValidDays());
        }
        if (coupon.getEndTime() != null) {
            return coupon.getEndTime();
        }
        return now.plusDays(30);
    }
}

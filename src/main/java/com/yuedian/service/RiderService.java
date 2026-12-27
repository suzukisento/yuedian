package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuedian.common.BizException;
import com.yuedian.common.BizStatus;
import com.yuedian.common.PageResult;
import com.yuedian.dto.Requests;
import com.yuedian.entity.AppUser;
import com.yuedian.entity.Rider;
import com.yuedian.mapper.AppUserMapper;
import com.yuedian.mapper.RiderMapper;
import com.yuedian.security.UserContext;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class RiderService {

    private final RiderMapper riderMapper;
    private final AppUserMapper userMapper;
    private final OrderService orderService;

    public Rider currentRider() {
        Rider rider = riderMapper.selectOne(Wrappers.<Rider>lambdaQuery()
                .eq(Rider::getAccountId, UserContext.userId()).last("limit 1"));
        if (rider == null) {
            throw BizException.forbidden("当前账号没有骑手档案");
        }
        return rider;
    }

    public Rider requireApprovedRider() {
        Rider rider = currentRider();
        if (!BizStatus.APPROVED.equals(rider.getStatus())) {
            throw BizException.forbidden("骑手身份尚未审核通过");
        }
        return rider;
    }

    public Views.RiderProfile profile() {
        Rider rider = currentRider();
        AppUser account = userMapper.selectById(UserContext.userId());
        return new Views.RiderProfile(rider, new Views.UserInfo(account.getId(), account.getUsername(),
                account.getNickname(), account.getPhone(), account.getAvatar(), account.getRole(), account.getStatus()));
    }

    public Rider updateProfile(Requests.RiderProfile request) {
        Rider rider = currentRider();
        rider.setName(request.name().trim());
        rider.setPhone(request.phone().trim());
        rider.setIdCardNo(request.idCardNo().trim());
        rider.setIdCardFront(request.idCardFront());
        rider.setIdCardBack(request.idCardBack());
        rider.setVehicleType(StringUtils.hasText(request.vehicleType()) ? request.vehicleType() : "电动车");
        riderMapper.updateById(rider);
        AppUser account = userMapper.selectById(UserContext.userId());
        account.setNickname(request.name().trim());
        account.setPhone(request.phone().trim());
        userMapper.updateById(account);
        return rider;
    }

    public Rider submit() {
        Rider rider = currentRider();
        if (!StringUtils.hasText(rider.getName()) || !StringUtils.hasText(rider.getPhone())
                || !StringUtils.hasText(rider.getIdCardNo()) || !StringUtils.hasText(rider.getIdCardFront())
                || !StringUtils.hasText(rider.getIdCardBack())) {
            throw new BizException("姓名、手机号、身份证号及正反面照片均为必填项");
        }
        if (BizStatus.APPROVED.equals(rider.getStatus())) {
            throw new BizException("骑手身份已审核通过，无需重复提交");
        }
        rider.setStatus(BizStatus.PENDING);
        rider.setRejectReason(null);
        riderMapper.updateById(rider);
        return rider;
    }

    public Rider online(boolean online) {
        Rider rider = requireApprovedRider();
        rider.setOnline(online ? 1 : 0);
        riderMapper.updateById(rider);
        return rider;
    }

    public List<Views.Order> hall() {
        requireApprovedRider();
        return orderService.riderHall();
    }

    public PageResult<Views.Order> orders(String status, long page, long size) {
        Rider rider = requireApprovedRider();
        return orderService.riderOrders(rider.getId(), status, page, size);
    }

    @Transactional
    public Views.Order accept(String orderNo) {
        Rider rider = requireApprovedRider();
        if (!Integer.valueOf(1).equals(rider.getOnline())) {
            throw new BizException("请先开启接单状态");
        }
        return orderService.riderAccept(rider.getId(), orderNo);
    }

    @Transactional
    public Views.Order complete(String orderNo) {
        Rider rider = requireApprovedRider();
        return orderService.riderComplete(rider.getId(), orderNo);
    }

    public Map<String, Object> stats() {
        Rider rider = requireApprovedRider();
        Map<String, Object> stats = orderService.riderStats(rider.getId());
        stats.put("online", Integer.valueOf(1).equals(rider.getOnline()));
        stats.put("rating", rider.getRating());
        stats.put("orderCount", rider.getOrderCount());
        return stats;
    }

    public Views.Order detail(String orderNo) {
        Rider rider = currentRider();
        return orderService.riderOrder(rider.getId(), orderNo);
    }
}

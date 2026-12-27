package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuedian.common.BizException;
import com.yuedian.dto.Requests;
import com.yuedian.entity.UserAddress;
import com.yuedian.mapper.UserAddressMapper;
import com.yuedian.security.UserContext;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AddressService {

    private final UserAddressMapper addressMapper;

    public List<Views.Address> list() {
        Long userId = UserContext.userId();
        return addressMapper.selectList(Wrappers.<UserAddress>lambdaQuery()
                        .eq(UserAddress::getUserId, userId)
                        .orderByDesc(UserAddress::getDefaultFlag)
                        .orderByDesc(UserAddress::getUpdatedAt))
                .stream().map(this::toView).toList();
    }

    @Transactional
    public Views.Address create(Requests.Address request) {
        Long userId = UserContext.userId();
        Long count = addressMapper.selectCount(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, userId));
        boolean makeDefault = Boolean.TRUE.equals(request.isDefault()) || count == 0;
        if (makeDefault) {
            clearDefault(userId);
        }
        UserAddress address = new UserAddress();
        apply(address, request);
        address.setUserId(userId);
        address.setDefaultFlag(makeDefault ? 1 : 0);
        addressMapper.insert(address);
        return toView(address);
    }

    @Transactional
    public Views.Address update(Long id, Requests.Address request) {
        UserAddress address = requireOwned(id);
        boolean makeDefault = Boolean.TRUE.equals(request.isDefault());
        if (makeDefault) {
            clearDefault(address.getUserId());
        }
        apply(address, request);
        address.setDefaultFlag(makeDefault ? 1 : address.getDefaultFlag());
        addressMapper.updateById(address);
        return toView(address);
    }

    public void delete(Long id) {
        UserAddress address = requireOwned(id);
        addressMapper.deleteById(id);
        if (Integer.valueOf(1).equals(address.getDefaultFlag())) {
            UserAddress next = addressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                    .eq(UserAddress::getUserId, address.getUserId())
                    .orderByDesc(UserAddress::getUpdatedAt)
                    .last("limit 1"));
            if (next != null) {
                next.setDefaultFlag(1);
                addressMapper.updateById(next);
            }
        }
    }

    public UserAddress requireOwned(Long id) {
        UserAddress address = addressMapper.selectById(id);
        if (address == null || !Objects.equals(address.getUserId(), UserContext.userId())) {
            throw BizException.notFound("收货地址不存在");
        }
        return address;
    }

    public Views.Address defaultAddress() {
        UserAddress address = addressMapper.selectOne(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, UserContext.userId())
                .orderByDesc(UserAddress::getDefaultFlag)
                .orderByDesc(UserAddress::getUpdatedAt)
                .last("limit 1"));
        return address == null ? null : toView(address);
    }

    public Views.Address toView(UserAddress address) {
        return new Views.Address(address.getId(), address.getReceiver(), address.getPhone(),
                address.getProvince(), address.getCity(), address.getDistrict(), address.getDetail(),
                address.getLabel(), Integer.valueOf(1).equals(address.getDefaultFlag()),
                address.getLatitude(), address.getLongitude());
    }

    private void clearDefault(Long userId) {
        List<UserAddress> addresses = addressMapper.selectList(Wrappers.<UserAddress>lambdaQuery()
                .eq(UserAddress::getUserId, userId)
                .eq(UserAddress::getDefaultFlag, 1));
        for (UserAddress item : addresses) {
            item.setDefaultFlag(0);
            addressMapper.updateById(item);
        }
    }

    private void apply(UserAddress address, Requests.Address request) {
        address.setReceiver(request.receiver().trim());
        address.setPhone(request.phone().trim());
        address.setProvince(request.province());
        address.setCity(request.city());
        address.setDistrict(request.district());
        address.setDetail(request.detail().trim());
        address.setLabel(StringUtils.hasText(request.label()) ? request.label() : "家");
        address.setLatitude(request.latitude());
        address.setLongitude(request.longitude());
    }
}

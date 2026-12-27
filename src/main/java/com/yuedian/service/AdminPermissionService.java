package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuedian.common.BizException;
import com.yuedian.common.BizStatus;
import com.yuedian.entity.AdminPermission;
import com.yuedian.entity.AppUser;
import com.yuedian.mapper.AdminPermissionMapper;
import com.yuedian.mapper.AppUserMapper;
import com.yuedian.security.Role;
import com.yuedian.security.UserContext;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AdminPermissionService {

    private static final Map<String, String> LABELS = new LinkedHashMap<>();

    static {
        LABELS.put("overview", "平台概览");
        LABELS.put("merchants", "商家审核/商家管理");
        LABELS.put("users", "用户管理");
        LABELS.put("riders", "骑手管理");
        LABELS.put("products", "商品管理");
        LABELS.put("orders", "订单管理");
        LABELS.put("coupons", "优惠券");
        LABELS.put("finance", "平台财务");
        LABELS.put("storage", "对象存储");
    }

    private final AppUserMapper userMapper;
    private final AdminPermissionMapper permissionMapper;

    public List<String> allKeys() {
        return List.copyOf(LABELS.keySet());
    }

    public List<Views.PermissionOption> options() {
        return LABELS.entrySet().stream()
                .map(entry -> new Views.PermissionOption(entry.getKey(), entry.getValue()))
                .toList();
    }

    public boolean isSuperAdmin(AppUser user) {
        return user != null && Integer.valueOf(1).equals(user.getSuperAdmin());
    }

    public List<String> permissions(AppUser user) {
        if (user == null) {
            return List.of();
        }
        if (isSuperAdmin(user)) {
            return allKeys();
        }
        return permissionMapper.selectList(Wrappers.<AdminPermission>lambdaQuery()
                        .eq(AdminPermission::getAccountId, user.getId())
                        .orderByAsc(AdminPermission::getId))
                .stream()
                .map(AdminPermission::getPermissionKey)
                .filter(LABELS::containsKey)
                .distinct()
                .toList();
    }

    public AppUser currentAdmin() {
        UserContext.required();
        AppUser user = userMapper.selectById(UserContext.userId());
        if (user == null || !Role.ADMIN.name().equals(user.getRole())) {
            throw BizException.forbidden("仅平台管理员可操作");
        }
        return user;
    }

    public void requireSuperAdmin() {
        if (!isSuperAdmin(currentAdmin())) {
            throw BizException.forbidden("仅超级管理员可操作");
        }
    }

    public void require(String permission) {
        AppUser user = currentAdmin();
        if (isSuperAdmin(user)) {
            return;
        }
        if (!StringUtils.hasText(permission) || !permissions(user).contains(permission)) {
            throw BizException.forbidden("当前管理员没有访问该页面的权限");
        }
    }

    public Map<String, Object> accessOverview() {
        requireSuperAdmin();
        List<Views.AdminAccess> admins = userMapper.selectList(Wrappers.<AppUser>lambdaQuery()
                        .eq(AppUser::getRole, Role.ADMIN.name())
                        .orderByAsc(AppUser::getId))
                .stream()
                .map(user -> new Views.AdminAccess(user.getId(), user.getUsername(), user.getNickname(),
                        user.getPhone(), isSuperAdmin(user), BizStatus.ACTIVE.equals(user.getStatus()),
                        permissions(user)))
                .toList();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("admins", admins);
        result.put("options", options());
        return result;
    }

    @Transactional
    public void updatePermissions(Long adminId, List<String> keys) {
        requireSuperAdmin();
        AppUser target = userMapper.selectById(adminId);
        if (target == null || !Role.ADMIN.name().equals(target.getRole())) {
            throw BizException.notFound("管理员账号不存在");
        }
        if (isSuperAdmin(target)) {
            throw new BizException("超级管理员默认拥有全部权限，无需单独授权");
        }
        List<String> selected = keys == null ? List.of() : keys.stream()
                .filter(StringUtils::hasText)
                .filter(LABELS::containsKey)
                .distinct()
                .toList();
        permissionMapper.delete(Wrappers.<AdminPermission>lambdaQuery()
                .eq(AdminPermission::getAccountId, adminId));
        for (String key : selected) {
            AdminPermission permission = new AdminPermission();
            permission.setAccountId(adminId);
            permission.setPermissionKey(key);
            permissionMapper.insert(permission);
        }
    }
}

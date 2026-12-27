package com.yuedian.security;

import com.yuedian.common.BizException;

public final class UserContext {

    private static final ThreadLocal<UserPrincipal> HOLDER = new ThreadLocal<>();

    private UserContext() {
    }

    public static void set(UserPrincipal principal) {
        HOLDER.set(principal);
    }

    public static UserPrincipal get() {
        return HOLDER.get();
    }

    public static UserPrincipal required() {
        UserPrincipal principal = HOLDER.get();
        if (principal == null) {
            throw BizException.unauthorized("请先登录");
        }
        return principal;
    }

    public static Long userId() {
        return required().id();
    }

    public static void clear() {
        HOLDER.remove();
    }
}

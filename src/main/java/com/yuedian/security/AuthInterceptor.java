package com.yuedian.security;

import com.yuedian.common.BizException;
import com.yuedian.common.BizStatus;
import com.yuedian.entity.AppUser;
import com.yuedian.mapper.AppUserMapper;
import com.yuedian.service.AdminPermissionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {

    private final JwtUtil jwtUtil;
    private final CacheService cacheService;
    private final AppUserMapper userMapper;
    private final AdminPermissionService adminPermissionService;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        String token = resolveToken(request);
        if (!StringUtils.hasText(token)) {
            throw BizException.unauthorized("请先登录后再操作");
        }
        if (cacheService.isTokenBlacklisted(token)) {
            throw BizException.unauthorized("登录已失效，请重新登录");
        }

        UserPrincipal principal;
        try {
            principal = jwtUtil.parse(token);
        } catch (Exception e) {
            throw BizException.unauthorized("登录已失效，请重新登录");
        }
        AppUser user = userMapper.selectById(principal.id());
        if (user == null || !principal.role().name().equals(user.getRole())) {
            throw BizException.unauthorized("登录已失效，请重新登录");
        }
        if (BizStatus.DISABLED.equals(user.getStatus())) {
            throw BizException.forbidden("账号已被停用，请联系平台客服");
        }
        int currentVersion = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        if (currentVersion != principal.tokenVersion()) {
            throw BizException.unauthorized("登录已失效，请重新登录");
        }
        UserContext.set(principal);

        RequireRole annotation = AnnotationUtils.findAnnotation(handlerMethod.getMethod(), RequireRole.class);
        if (annotation == null) {
            annotation = AnnotationUtils.findAnnotation(handlerMethod.getBeanType(), RequireRole.class);
        }
        if (annotation != null && Arrays.stream(annotation.value()).noneMatch(role -> role == principal.role())) {
            throw BizException.forbidden("当前账号无权执行此操作");
        }
        if (principal.role() == Role.ADMIN && request.getRequestURI().startsWith("/api/admin/")) {
            String path = request.getRequestURI();
            if (path.startsWith("/api/admin/admins") || path.startsWith("/api/admin/permissions")) {
                adminPermissionService.requireSuperAdmin();
            } else {
                String permission = adminPermissionFor(path);
                if (permission == null) {
                    adminPermissionService.requireSuperAdmin();
                } else {
                    adminPermissionService.require(permission);
                }
            }
        }
        return true;
    }

    private String adminPermissionFor(String path) {
        if (path.startsWith("/api/admin/dashboard")) return "overview";
        if (path.startsWith("/api/admin/merchants")) return "merchants";
        if (path.startsWith("/api/admin/users")) return "users";
        if (path.startsWith("/api/admin/riders")) return "riders";
        if (path.startsWith("/api/admin/products")) return "products";
        if (path.startsWith("/api/admin/orders")) return "orders";
        if (path.startsWith("/api/admin/coupons")) return "coupons";
        if (path.startsWith("/api/admin/finance")) return "finance";
        if (path.startsWith("/api/admin/storage")) return "storage";
        return null;
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response,
                                Object handler, Exception ex) {
        UserContext.clear();
    }

    public static String resolveToken(HttpServletRequest request) {
        String authorization = request.getHeader("Authorization");
        if (StringUtils.hasText(authorization) && authorization.startsWith("Bearer ")) {
            return authorization.substring(7).trim();
        }
        return null;
    }
}

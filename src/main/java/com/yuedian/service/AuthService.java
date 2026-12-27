package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuedian.common.BizException;
import com.yuedian.common.BizStatus;
import com.yuedian.dto.Requests;
import com.yuedian.entity.AppUser;
import com.yuedian.entity.Merchant;
import com.yuedian.entity.Rider;
import com.yuedian.mapper.AppUserMapper;
import com.yuedian.mapper.MerchantMapper;
import com.yuedian.mapper.RiderMapper;
import com.yuedian.security.CacheService;
import com.yuedian.security.JwtUtil;
import com.yuedian.security.Role;
import com.yuedian.security.UserContext;
import com.yuedian.security.UserPrincipal;
import com.yuedian.security.WechatBindData;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final AppUserMapper userMapper;
    private final MerchantMapper merchantMapper;
    private final RiderMapper riderMapper;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;
    private final CacheService cacheService;
    private final SmsService smsService;
    private final AdminPermissionService adminPermissionService;
    private final ObjectMapper objectMapper;

    @Value("${app.wechat.miniapp.appid:}")
    private String miniAppId;

    @Value("${app.wechat.miniapp.secret:}")
    private String miniAppSecret;

    public Views.Auth login(Requests.Login request) {
        Role role = parseRole(request.role());
        AppUser user = userMapper.selectOne(Wrappers.<AppUser>lambdaQuery()
                .eq(AppUser::getUsername, request.username().trim())
                .eq(AppUser::getRole, role.name())
                .last("limit 1"));
        if (user == null || !passwordEncoder.matches(request.password(), user.getPassword())) {
            throw new BizException(401, "账号或密码不正确");
        }
        assertActive(user);
        user.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(user);
        return buildAuth(user, tokenFor(user, role));
    }

    @Transactional
    public Views.Auth register(Requests.Register request) {
        Role role = parseRole(request.role());
        if (role == Role.ADMIN) {
            throw new BizException("平台管理员账号由系统分配，不支持自主注册");
        }
        String username = request.username().trim();
        Long count = userMapper.selectCount(Wrappers.<AppUser>lambdaQuery()
                .eq(AppUser::getUsername, username)
                .eq(AppUser::getRole, role.name()));
        if (count > 0) {
            throw new BizException("该账号已存在，请更换账号名");
        }
        if (!request.password().matches("^(?=.*[A-Za-z0-9]).{6,32}$")) {
            throw new BizException("密码需为 6-32 位字母或数字组合");
        }
        String nickname = StringUtils.hasText(request.nickname())
                ? request.nickname().trim()
                : defaultNickname(role);
        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(request.password()));
        user.setRole(role.name());
        user.setNickname(nickname);
        user.setPhone(request.phone());
        user.setStatus(BizStatus.ACTIVE);
        user.setTokenVersion(0);
        userMapper.insert(user);
        createProfile(user, nickname);
        return buildAuth(user, tokenFor(user, role));
    }

    @Transactional
    public Views.WechatLoginResult wechatLogin(Requests.WechatLogin request) {
        Role role = parseRole(StringUtils.hasText(request.role()) ? request.role() : Role.USER.name());
        if (role == Role.ADMIN) {
            throw new BizException("平台管理员请使用账号密码登录");
        }
        String openid = resolveOpenid(request.code());
        AppUser user = findByOpenid(openid, role);
        if (user == null) {
            return bindResult(openid, role, request.nickname(), request.avatar(), null, true);
        }
        assertActive(user);
        if (StringUtils.hasText(request.nickname())) {
            user.setNickname(request.nickname());
        }
        if (StringUtils.hasText(request.avatar())) {
            user.setAvatar(request.avatar());
        }
        user.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(user);
        if (!StringUtils.hasText(user.getPhone())) {
            return bindResult(openid, role, user.getNickname(), user.getAvatar(), user.getId(), false);
        }
        return new Views.WechatLoginResult(false, null, false, "登录成功",
                buildAuth(user, tokenFor(user, role)));
    }

    @Transactional
    public Views.Auth bindWechatPhone(Requests.BindWechatPhone request) {
        WechatBindData bind;
        try {
            bind = jwtUtil.parseWechatBindToken(request.bindToken());
        } catch (Exception e) {
            throw new BizException(401, "绑定凭证已失效，请重新微信登录");
        }
        if (bind.role() == Role.ADMIN) {
            throw new BizException("平台管理员不支持微信绑定");
        }
        String phone = request.phone().trim();
        smsService.verify(phone, SmsService.SCENE_WECHAT_BIND, request.code());

        AppUser existing = bind.existingUserId() == null ? null : userMapper.selectById(bind.existingUserId());
        AppUser phoneUser = userMapper.selectOne(Wrappers.<AppUser>lambdaQuery()
                .eq(AppUser::getPhone, phone)
                .eq(AppUser::getRole, bind.role().name())
                .last("limit 1"));
        AppUser openidOwner = findByOpenid(bind.openid(), bind.role());

        AppUser target;
        if (phoneUser != null) {
            target = phoneUser;
            if (openidOwner != null && !openidOwner.getId().equals(target.getId())) {
                if (existing == null || !openidOwner.getId().equals(existing.getId())) {
                    throw new BizException("该微信已绑定其他账号，请联系平台客服");
                }
                clearWechatIdentity(openidOwner);
            }
            target.setOpenid(bind.openid());
            target.setPhone(phone);
            target.setStatus(BizStatus.ACTIVE);
            applyWechatProfile(target, bind);
            target.setLastLoginAt(LocalDateTime.now());
            userMapper.updateById(target);
            if (existing != null && !existing.getId().equals(target.getId())) {
                clearWechatIdentity(existing);
            }
            return buildAuth(target, tokenFor(target, bind.role()));
        }

        if (existing != null) {
            existing.setPhone(phone);
            existing.setOpenid(bind.openid());
            existing.setStatus(BizStatus.ACTIVE);
            applyWechatProfile(existing, bind);
            existing.setLastLoginAt(LocalDateTime.now());
            userMapper.updateById(existing);
            return buildAuth(existing, tokenFor(existing, bind.role()));
        }

        AppUser user = new AppUser();
        user.setUsername(newWechatUsername());
        user.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setRole(bind.role().name());
        user.setNickname(StringUtils.hasText(bind.nickname()) ? bind.nickname() : defaultNickname(bind.role()));
        user.setAvatar(bind.avatar());
        user.setPhone(phone);
        user.setOpenid(bind.openid());
        user.setStatus(BizStatus.ACTIVE);
        user.setTokenVersion(0);
        userMapper.insert(user);
        createProfile(user, user.getNickname());
        user.setLastLoginAt(LocalDateTime.now());
        userMapper.updateById(user);
        return buildAuth(user, tokenFor(user, bind.role()));
    }

    public Views.SmsSendResult sendSms(Requests.SmsSend request) {
        if (SmsService.SCENE_WECHAT_BIND.equals(request.scene())) {
            if (!StringUtils.hasText(request.bindToken())) {
                throw new BizException(401, "请先进行微信登录");
            }
            try {
                WechatBindData bind = jwtUtil.parseWechatBindToken(request.bindToken());
                if (bind.role() == Role.ADMIN) {
                    throw new BizException("平台管理员不支持微信绑定");
                }
            } catch (BizException e) {
                throw e;
            } catch (Exception e) {
                throw new BizException(401, "绑定凭证已失效，请重新微信登录");
            }
        }
        return smsService.send(request.phone(), request.scene());
    }

    public Views.Auth me() {
        AppUser user = requireUser(UserContext.userId());
        return buildAuth(user, null);
    }

    public Views.UserInfo updateProfile(Requests.UpdateProfile request) {
        AppUser user = requireUser(UserContext.userId());
        if (StringUtils.hasText(request.nickname())) {
            user.setNickname(request.nickname().trim());
        }
        if (StringUtils.hasText(request.phone())) {
            user.setPhone(request.phone().trim());
        }
        if (StringUtils.hasText(request.avatar())) {
            user.setAvatar(request.avatar());
        }
        userMapper.updateById(user);
        return toUserInfo(user);
    }

    public void logout(String token) {
        if (StringUtils.hasText(token)) {
            cacheService.blacklistToken(token, jwtUtil.getExpireSeconds());
        }
    }

    public AppUser requireUser(Long id) {
        AppUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.unauthorized("账号不存在");
        }
        return user;
    }

    private AppUser findByOpenid(String openid, Role role) {
        if (!StringUtils.hasText(openid)) {
            return null;
        }
        return userMapper.selectOne(Wrappers.<AppUser>lambdaQuery()
                .eq(AppUser::getOpenid, openid)
                .eq(AppUser::getRole, role.name())
                .last("limit 1"));
    }

    private Views.WechatLoginResult bindResult(String openid, Role role, String nickname, String avatar,
                                               Long existingUserId, boolean newUser) {
        String bindToken = jwtUtil.generateWechatBindToken(
                new WechatBindData(openid, role, nickname, avatar, existingUserId));
        return new Views.WechatLoginResult(true, bindToken, newUser,
                "首次微信登录需先绑定手机号", null);
    }

    private void applyWechatProfile(AppUser user, WechatBindData bind) {
        // 绑定到已有手机号账号时，保留原账号昵称/头像，避免微信登录覆盖用户资料。
        if (!StringUtils.hasText(user.getNickname()) && StringUtils.hasText(bind.nickname())) {
            user.setNickname(bind.nickname());
        }
        if (!StringUtils.hasText(user.getAvatar()) && StringUtils.hasText(bind.avatar())) {
            user.setAvatar(bind.avatar());
        }
    }

    private void clearWechatIdentity(AppUser user) {
        userMapper.update(null, Wrappers.<AppUser>lambdaUpdate()
                .eq(AppUser::getId, user.getId())
                .set(AppUser::getOpenid, null)
                .set(AppUser::getPhone, null)
                .set(AppUser::getStatus, BizStatus.DISABLED)
                .set(AppUser::getTokenVersion, (user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1));
    }

    private String newWechatUsername() {
        return "wx_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    private String tokenFor(AppUser user, Role role) {
        int version = user.getTokenVersion() == null ? 0 : user.getTokenVersion();
        return jwtUtil.generate(new UserPrincipal(user.getId(), user.getUsername(), role, version));
    }

    private Views.Auth buildAuth(AppUser user, String token) {
        Role role = Role.valueOf(user.getRole());
        Merchant merchant = role == Role.MERCHANT
                ? merchantMapper.selectOne(Wrappers.<Merchant>lambdaQuery()
                .eq(Merchant::getAccountId, user.getId()).last("limit 1"))
                : null;
        Rider rider = role == Role.RIDER
                ? riderMapper.selectOne(Wrappers.<Rider>lambdaQuery()
                .eq(Rider::getAccountId, user.getId()).last("limit 1"))
                : null;
        boolean superAdmin = role == Role.ADMIN && adminPermissionService.isSuperAdmin(user);
        List<String> permissions = role == Role.ADMIN
                ? adminPermissionService.permissions(user)
                : List.of();
        return new Views.Auth(token, toUserInfo(user), merchant, rider, superAdmin, permissions);
    }

    private Views.UserInfo toUserInfo(AppUser user) {
        return new Views.UserInfo(user.getId(), user.getUsername(), user.getNickname(), user.getPhone(),
                user.getAvatar(), user.getRole(), user.getStatus());
    }

    private void createProfile(AppUser user, String nickname) {
        Role role = Role.valueOf(user.getRole());
        if (role == Role.MERCHANT) {
            Merchant merchant = new Merchant();
            merchant.setAccountId(user.getId());
            merchant.setShopName(nickname + "的店铺");
            merchant.setContactName(nickname);
            merchant.setContactPhone(user.getPhone());
            merchant.setDescription("这家店还没有填写简介");
            merchant.setStatus(BizStatus.DRAFT);
            merchant.setDeliveryFee(BigDecimal.valueOf(3));
            merchant.setMinOrderAmount(BigDecimal.ZERO);
            merchant.setPackingFee(BigDecimal.ONE);
            merchant.setRating(BigDecimal.valueOf(5));
            merchant.setMonthlySales(0);
            merchant.setBusinessHours("09:00-21:00");
            merchantMapper.insert(merchant);
        } else if (role == Role.RIDER) {
            Rider rider = new Rider();
            rider.setAccountId(user.getId());
            rider.setName(nickname);
            rider.setPhone(user.getPhone() == null ? "" : user.getPhone());
            rider.setVehicleType("电动车");
            rider.setStatus(BizStatus.DRAFT);
            rider.setOnline(0);
            rider.setRating(BigDecimal.valueOf(5));
            rider.setOrderCount(0);
            riderMapper.insert(rider);
        }
    }

    private void assertActive(AppUser user) {
        if (BizStatus.DISABLED.equals(user.getStatus())) {
            throw BizException.forbidden("账号已被停用，请联系平台客服");
        }
    }

    private Role parseRole(String value) {
        try {
            return Role.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            throw new BizException("登录身份不正确");
        }
    }

    private String defaultNickname(Role role) {
        String suffix = String.valueOf(System.currentTimeMillis()).substring(8);
        return switch (role) {
            case MERCHANT -> "新商家" + suffix;
            case RIDER -> "骑手" + suffix;
            default -> "悦点用户" + suffix;
        };
    }

    private String resolveOpenid(String code) {
        if (!StringUtils.hasText(miniAppId) || !StringUtils.hasText(miniAppSecret)) {
            log.info("WeChat MiniApp is not configured, using demo openid for code {}", code);
            return "mock-" + code;
        }
        try {
            String url = "https://api.weixin.qq.com/sns/jscode2session?appid="
                    + URLEncoder.encode(miniAppId, StandardCharsets.UTF_8)
                    + "&secret=" + URLEncoder.encode(miniAppSecret, StandardCharsets.UTF_8)
                    + "&js_code=" + URLEncoder.encode(code, StandardCharsets.UTF_8)
                    + "&grant_type=authorization_code";
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(8)).GET().build();
            HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            JsonNode json = objectMapper.readTree(response.body());
            if (json.hasNonNull("openid")) {
                return json.get("openid").asText();
            }
            throw new BizException("微信登录失败：" + json.path("errmsg").asText("未知错误"));
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("WeChat code2session failed", e);
            throw new BizException("微信登录暂时不可用，请稍后重试");
        }
    }
}

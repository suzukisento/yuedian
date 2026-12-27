package com.yuedian.service;

import com.aliyuncs.DefaultAcsClient;
import com.aliyuncs.IAcsClient;
import com.aliyuncs.dysmsapi.model.v20170525.SendSmsRequest;
import com.aliyuncs.dysmsapi.model.v20170525.SendSmsResponse;
import com.aliyuncs.profile.DefaultProfile;
import com.yuedian.common.BizException;
import com.yuedian.security.CacheService;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.time.LocalDate;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class SmsService {

    public static final String SCENE_WECHAT_BIND = "WECHAT_BIND";

    private final CacheService cacheService;

    @Value("${app.sms.provider:mock}")
    private String provider;

    @Value("${app.sms.debug-code:false}")
    private boolean debugCode;

    @Value("${app.sms.code-ttl-seconds:300}")
    private long codeTtlSeconds;

    @Value("${app.sms.cooldown-seconds:60}")
    private long cooldownSeconds;

    @Value("${app.sms.daily-limit:10}")
    private int dailyLimit;

    @Value("${app.sms.aliyun.access-key-id:}")
    private String accessKeyId;

    @Value("${app.sms.aliyun.access-key-secret:}")
    private String accessKeySecret;

    @Value("${app.sms.aliyun.sign-name:}")
    private String signName;

    @Value("${app.sms.aliyun.template-code:}")
    private String templateCode;

    @Value("${app.sms.aliyun.region-id:cn-hangzhou}")
    private String regionId;

    public Views.SmsSendResult send(String phone, String scene) {
        if (!SCENE_WECHAT_BIND.equals(scene)) {
            throw new BizException("不支持的验证码场景");
        }
        String normalized = normalizePhone(phone);
        String cooldownKey = "sms:cooldown:" + normalized;
        if (!cacheService.setIfAbsent(cooldownKey, Duration.ofSeconds(cooldownSeconds))) {
            throw new BizException("验证码发送过于频繁，请 " + cooldownSeconds + " 秒后重试");
        }

        String countKey = "sms:daily:" + normalized + ":" + LocalDate.now();
        Integer sentToday = cacheService.get(countKey, Integer.class);
        if (sentToday != null && sentToday >= dailyLimit) {
            cacheService.delete(cooldownKey);
            throw new BizException("该手机号今日验证码发送次数已达上限");
        }

        String code = String.format("%06d", ThreadLocalRandom.current().nextInt(1_000_000));
        try {
            if ("aliyun".equalsIgnoreCase(provider)) {
                sendAliyun(normalized, code);
            } else {
                log.info("Mock SMS code for {} scene={} code={}", mask(normalized), scene, code);
            }
        } catch (BizException e) {
            cacheService.delete(cooldownKey);
            throw e;
        } catch (Exception e) {
            cacheService.delete(cooldownKey);
            log.error("Failed to send SMS to {}", mask(normalized), e);
            throw new BizException("短信发送失败，请稍后重试");
        }

        cacheService.put("sms:code:" + scene + ":" + normalized, code, Duration.ofSeconds(codeTtlSeconds));
        cacheService.put(countKey, (sentToday == null ? 0 : sentToday) + 1, Duration.ofDays(1));
        String debug = debugCode ? code : null;
        return new Views.SmsSendResult(true, "验证码已发送", debug);
    }

    public void verify(String phone, String scene, String code) {
        String normalized = normalizePhone(phone);
        String key = "sms:code:" + scene + ":" + normalized;
        String saved = cacheService.get(key, String.class);
        if (!StringUtils.hasText(saved) || !saved.equals(code)) {
            throw new BizException("短信验证码不正确或已过期");
        }
        cacheService.delete(key);
    }

    private void sendAliyun(String phone, String code) throws Exception {
        if (!StringUtils.hasText(accessKeyId) || !StringUtils.hasText(accessKeySecret)
                || !StringUtils.hasText(signName) || !StringUtils.hasText(templateCode)) {
            throw new BizException("短信服务未配置完整，请检查阿里云短信参数");
        }
        DefaultProfile profile = DefaultProfile.getProfile(regionId, accessKeyId, accessKeySecret);
        IAcsClient client = new DefaultAcsClient(profile);
        SendSmsRequest request = new SendSmsRequest();
        request.setPhoneNumbers(phone);
        request.setSignName(signName);
        request.setTemplateCode(templateCode);
        request.setTemplateParam("{\"code\":\"" + code + "\"}");
        SendSmsResponse response = client.getAcsResponse(request);
        if (!"OK".equals(response.getCode())) {
            throw new BizException("短信发送失败：" + response.getMessage());
        }
    }

    private String normalizePhone(String phone) {
        String normalized = phone == null ? "" : phone.trim();
        if (!normalized.matches("^1\\d{10}$")) {
            throw new BizException("手机号格式不正确");
        }
        return normalized;
    }

    private String mask(String phone) {
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }
}

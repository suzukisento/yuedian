package com.yuedian.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yuedian.common.AppUtil;
import com.yuedian.common.BizException;
import com.yuedian.common.OrderStatus;
import com.yuedian.entity.AppUser;
import com.yuedian.entity.BizOrder;
import com.yuedian.entity.PaymentRecord;
import com.yuedian.mapper.AppUserMapper;
import com.yuedian.mapper.BizOrderMapper;
import com.yuedian.mapper.PaymentRecordMapper;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private static final String WECHAT_BASE = "https://api.mch.weixin.qq.com";

    private final BizOrderMapper orderMapper;
    private final PaymentRecordMapper paymentMapper;
    private final AppUserMapper userMapper;
    private final OrderService orderService;
    private final ObjectMapper objectMapper;

    @Value("${app.wechat.pay.enabled:false}")
    private boolean payEnabled;

    @Value("${app.wechat.pay.appid:}")
    private String payAppId;

    @Value("${app.wechat.pay.mchid:}")
    private String mchId;

    @Value("${app.wechat.pay.serial-no:}")
    private String merchantSerialNo;

    @Value("${app.wechat.pay.private-key-path:}")
    private String privateKeyPath;

    @Value("${app.wechat.pay.api-v3-key:}")
    private String apiV3Key;

    @Value("${app.wechat.pay.platform-cert-path:}")
    private String platformCertPath;

    @Value("${app.wechat.pay.notify-url:}")
    private String notifyUrl;

    public Views.PaymentParams prepay(Long userId, String orderNo) {
        BizOrder order = orderService.requireUserOrder(userId, orderNo);
        if (!OrderStatus.PENDING_PAYMENT.equals(order.getStatus())) {
            throw new BizException("订单当前状态不可支付");
        }
        if (!payEnabled) {
            return new Views.PaymentParams(true, orderNo, AppUtil.money(order.getPayAmount()), null,
                    String.valueOf(System.currentTimeMillis() / 1000), null, null, "RSA", null,
                    "演示模式：确认后即视为微信支付成功");
        }
        AppUser user = userMapper.selectById(userId);
        if (user == null || !StringUtils.hasText(user.getOpenid()) || user.getOpenid().startsWith("mock-")) {
            throw new BizException("请使用微信小程序登录后再发起微信支付");
        }
        assertPayConfigured();
        try {
            String body = objectMapper.writeValueAsString(Map.of(
                    "appid", payAppId,
                    "mchid", mchId,
                    "description", "悦点外卖订单 " + orderNo,
                    "out_trade_no", orderNo,
                    "notify_url", notifyUrl,
                    "amount", Map.of("total", order.getPayAmount().movePointRight(2).intValueExact(),
                            "currency", "CNY"),
                    "payer", Map.of("openid", user.getOpenid())
            ));
            String path = "/v3/pay/transactions/jsapi";
            String response = request("POST", path, body);
            JsonNode json = objectMapper.readTree(response);
            String prepayId = json.path("prepay_id").asText();
            if (!StringUtils.hasText(prepayId)) {
                throw new BizException("微信支付下单失败");
            }
            saveRecord(order, "WECHAT", "CREATED", null, prepayId, response);
            String timeStamp = String.valueOf(System.currentTimeMillis() / 1000);
            String nonce = UUID.randomUUID().toString().replace("-", "");
            String packageValue = "prepay_id=" + prepayId;
            String paySign = sign(payAppId + "\n" + timeStamp + "\n" + nonce + "\n" + packageValue + "\n");
            return new Views.PaymentParams(false, orderNo, AppUtil.money(order.getPayAmount()), payAppId,
                    timeStamp, nonce, packageValue, "RSA", paySign, null);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("WeChat prepay failed for {}", orderNo, e);
            throw new BizException("微信支付下单失败，请稍后重试");
        }
    }

    @Transactional
    public Views.Order mockSuccess(Long userId, String orderNo) {
        BizOrder order = orderService.requireUserOrder(userId, orderNo);
        if (payEnabled) {
            throw new BizException("当前为微信支付环境，不能使用演示支付");
        }
        if (OrderStatus.PENDING_PAYMENT.equals(order.getStatus())) {
            String transactionId = "MOCK" + System.currentTimeMillis();
            saveRecord(order, "MOCK", "SUCCESS", transactionId, null, "{\"mock\":true}");
            orderService.markPaid(orderNo, "MOCK", transactionId, order.getPayAmount());
        }
        return orderService.userOrder(userId, orderNo);
    }

    @Transactional
    public void handleWechatNotify(String body, String timestamp, String nonce, String signature) {
        try {
            verifyNotify(timestamp, nonce, signature, body);
            JsonNode root = objectMapper.readTree(body);
            JsonNode resource = root.path("resource");
            String plain = decryptResource(resource.path("ciphertext").asText(),
                    resource.path("nonce").asText(), resource.path("associated_data").asText());
            JsonNode data = objectMapper.readTree(plain);
            String tradeState = data.path("trade_state").asText();
            if (!"SUCCESS".equals(tradeState)) {
                log.info("Ignore WeChat payment notify with state {}", tradeState);
                return;
            }
            String orderNo = data.path("out_trade_no").asText();
            String transactionId = data.path("transaction_id").asText();
            BigDecimal amount = BigDecimal.valueOf(data.path("amount").path("total").asLong())
                    .movePointLeft(2);
            BizOrder order = orderService.requireOrder(orderNo);
            if (order.getPayAmount().compareTo(amount) != 0) {
                throw new BizException("支付金额校验失败");
            }
            saveRecord(order, "WECHAT", "SUCCESS", transactionId, null, plain);
            orderService.markPaid(orderNo, "WECHAT", transactionId, amount);
        } catch (Exception e) {
            log.error("WeChat payment notify failed", e);
            throw new BizException("支付回调处理失败");
        }
    }

    public Map<String, String> notifyAck() {
        Map<String, String> result = new LinkedHashMap<>();
        result.put("code", "SUCCESS");
        result.put("message", "成功");
        return result;
    }

    private String request(String method, String path, String body) throws Exception {
        String timestamp = String.valueOf(System.currentTimeMillis() / 1000);
        String nonce = UUID.randomUUID().toString().replace("-", "");
        String message = method + "\n" + path + "\n" + timestamp + "\n" + nonce + "\n" + body + "\n";
        String signature = sign(message);
        String authorization = "WECHATPAY2-SHA256-RSA2048 "
                + "mchid=\"" + mchId + "\","
                + "nonce_str=\"" + nonce + "\","
                + "signature=\"" + signature + "\","
                + "timestamp=\"" + timestamp + "\","
                + "serial_no=\"" + merchantSerialNo + "\"";
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(WECHAT_BASE + path))
                .timeout(Duration.ofSeconds(15))
                .header("Authorization", authorization)
                .header("Accept", "application/json")
                .header("Content-Type", "application/json")
                .header("User-Agent", "Yuedian/1.0")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            log.error("WeChat API {} failed: {} {}", path, response.statusCode(), response.body());
            throw new BizException("微信支付服务返回异常");
        }
        return response.body();
    }

    private String sign(String message) throws Exception {
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(loadPrivateKey());
        signature.update(message.getBytes(StandardCharsets.UTF_8));
        return Base64.getEncoder().encodeToString(signature.sign());
    }

    private void verifyNotify(String timestamp, String nonce, String signature, String body) throws Exception {
        if (!StringUtils.hasText(platformCertPath)) {
            throw new BizException("未配置微信支付平台证书，拒绝处理回调");
        }
        X509Certificate certificate = loadPlatformCertificate();
        Signature verifier = Signature.getInstance("SHA256withRSA");
        PublicKey publicKey = certificate.getPublicKey();
        verifier.initVerify(publicKey);
        String message = timestamp + "\n" + nonce + "\n" + body + "\n";
        verifier.update(message.getBytes(StandardCharsets.UTF_8));
        if (!verifier.verify(Base64.getDecoder().decode(signature))) {
            throw new BizException("微信支付回调签名校验失败");
        }
    }

    private String decryptResource(String ciphertext, String nonce, String associatedData) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        SecretKeySpec key = new SecretKeySpec(apiV3Key.getBytes(StandardCharsets.UTF_8), "AES");
        GCMParameterSpec spec = new GCMParameterSpec(128, nonce.getBytes(StandardCharsets.UTF_8));
        cipher.init(Cipher.DECRYPT_MODE, key, spec);
        if (StringUtils.hasText(associatedData)) {
            cipher.updateAAD(associatedData.getBytes(StandardCharsets.UTF_8));
        }
        return new String(cipher.doFinal(Base64.getDecoder().decode(ciphertext)), StandardCharsets.UTF_8);
    }

    private PrivateKey loadPrivateKey() throws Exception {
        String pem = Files.readString(Path.of(privateKeyPath), StandardCharsets.UTF_8)
                .replace("-----BEGIN PRIVATE KEY-----", "")
                .replace("-----END PRIVATE KEY-----", "")
                .replaceAll("\\s", "");
        byte[] der = Base64.getDecoder().decode(pem);
        return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(der));
    }

    private X509Certificate loadPlatformCertificate() throws Exception {
        byte[] bytes = Files.readAllBytes(Path.of(platformCertPath));
        CertificateFactory factory = CertificateFactory.getInstance("X.509");
        return (X509Certificate) factory.generateCertificate(new ByteArrayInputStream(bytes));
    }

    private void assertPayConfigured() {
        if (!StringUtils.hasText(payAppId) || !StringUtils.hasText(mchId)
                || !StringUtils.hasText(merchantSerialNo) || !StringUtils.hasText(privateKeyPath)
                || !StringUtils.hasText(apiV3Key) || !StringUtils.hasText(notifyUrl)) {
            throw new BizException("微信支付参数未配置完整，请检查服务端环境变量");
        }
    }

    private void saveRecord(BizOrder order, String provider, String status, String transactionId,
                            String prepayId, String raw) {
        PaymentRecord record = paymentMapper.selectOne(Wrappers.<PaymentRecord>lambdaQuery()
                .eq(PaymentRecord::getOrderNo, order.getOrderNo())
                .orderByDesc(PaymentRecord::getId)
                .last("limit 1"));
        if (record == null) {
            record = new PaymentRecord();
            record.setOrderNo(order.getOrderNo());
            record.setUserId(order.getUserId());
            record.setProvider(provider);
            record.setAmount(order.getPayAmount());
            record.setStatus(status);
            record.setTransactionId(transactionId);
            record.setPrepayId(prepayId);
            record.setRawResponse(raw);
            paymentMapper.insert(record);
        } else {
            record.setProvider(provider);
            record.setStatus(status);
            record.setTransactionId(transactionId);
            if (prepayId != null) {
                record.setPrepayId(prepayId);
            }
            record.setRawResponse(raw);
            paymentMapper.updateById(record);
        }
    }
}

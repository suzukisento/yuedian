package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.security.UserContext;
import com.yuedian.service.PaymentService;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/{orderNo}/prepay")
    @RequireRole(Role.USER)
    public ApiResponse<Views.PaymentParams> prepay(@PathVariable String orderNo) {
        return ApiResponse.ok(paymentService.prepay(UserContext.userId(), orderNo));
    }

    @PostMapping("/{orderNo}/mock-success")
    @RequireRole(Role.USER)
    public ApiResponse<Views.Order> mockSuccess(@PathVariable String orderNo) {
        return ApiResponse.ok(paymentService.mockSuccess(UserContext.userId(), orderNo));
    }

    @PostMapping(value = "/wechat/notify", produces = MediaType.APPLICATION_JSON_VALUE)
    public Map<String, String> notify(@RequestBody String body,
                                      @RequestHeader("Wechatpay-Timestamp") String timestamp,
                                      @RequestHeader("Wechatpay-Nonce") String nonce,
                                      @RequestHeader("Wechatpay-Signature") String signature) {
        paymentService.handleWechatNotify(body, timestamp, nonce, signature);
        return paymentService.notifyAck();
    }
}

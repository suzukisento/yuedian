package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.dto.Requests;
import com.yuedian.security.AuthInterceptor;
import com.yuedian.service.AuthService;
import com.yuedian.vo.Views;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ApiResponse<Views.Auth> login(@Valid @RequestBody Requests.Login request) {
        return ApiResponse.ok(authService.login(request));
    }

    @PostMapping("/register")
    public ApiResponse<Views.Auth> register(@Valid @RequestBody Requests.Register request) {
        return ApiResponse.ok(authService.register(request));
    }

    @PostMapping("/wechat")
    public ApiResponse<Views.WechatLoginResult> wechat(@Valid @RequestBody Requests.WechatLogin request) {
        return ApiResponse.ok(authService.wechatLogin(request));
    }

    @PostMapping("/wechat/bind-phone")
    public ApiResponse<Views.Auth> bindWechatPhone(@Valid @RequestBody Requests.BindWechatPhone request) {
        return ApiResponse.ok(authService.bindWechatPhone(request));
    }

    @PostMapping("/sms/send")
    public ApiResponse<Views.SmsSendResult> sendSms(@Valid @RequestBody Requests.SmsSend request) {
        return ApiResponse.ok(authService.sendSms(request));
    }

    @GetMapping("/me")
    public ApiResponse<Views.Auth> me() {
        return ApiResponse.ok(authService.me());
    }

    @PutMapping("/profile")
    public ApiResponse<Views.UserInfo> updateProfile(@Valid @RequestBody Requests.UpdateProfile request) {
        return ApiResponse.ok(authService.updateProfile(request));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(HttpServletRequest request) {
        authService.logout(AuthInterceptor.resolveToken(request));
        return ApiResponse.ok();
    }
}

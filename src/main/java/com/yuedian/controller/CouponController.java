package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.CouponService;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/coupons")
@RequireRole(Role.USER)
@RequiredArgsConstructor
public class CouponController {

    private final CouponService couponService;

    @PostMapping("/claim/{shareCode}")
    public ApiResponse<Views.CouponInfo> claim(@PathVariable String shareCode) {
        return ApiResponse.ok(couponService.claim(shareCode));
    }

    @GetMapping("/mine")
    public ApiResponse<List<Views.CouponInfo>> mine(@RequestParam(required = false) Long merchantId) {
        return ApiResponse.ok(couponService.mine(merchantId));
    }
}

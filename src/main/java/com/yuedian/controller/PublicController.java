package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.security.CacheService;
import com.yuedian.service.PublicService;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/public")
@RequiredArgsConstructor
public class PublicController {

    private final PublicService publicService;
    private final CacheService cacheService;

    @Value("${app.cache.home-ttl-seconds:45}")
    private long homeTtl;

    @GetMapping("/home")
    public ApiResponse<Views.Home> home(@RequestParam(required = false) String keyword) {
        if (keyword != null && !keyword.isBlank()) {
            return ApiResponse.ok(publicService.home(keyword));
        }
        Views.Home cached = cacheService.get("public:home:v1", Views.Home.class);
        if (cached != null) {
            return ApiResponse.ok(cached);
        }
        Views.Home home = publicService.home(null);
        cacheService.put("public:home:v1", home, Duration.ofSeconds(homeTtl));
        return ApiResponse.ok(home);
    }

    @GetMapping("/merchants")
    public ApiResponse<List<Views.MerchantCard>> merchants(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(publicService.approvedMerchants(keyword));
    }

    @GetMapping("/merchants/{id}")
    public ApiResponse<Views.Store> store(@PathVariable Long id) {
        return ApiResponse.ok(publicService.store(id));
    }

    @GetMapping("/coupons/share/{code}")
    public ApiResponse<Views.ShareCoupon> coupon(@PathVariable String code) {
        return ApiResponse.ok(publicService.shareCoupon(code));
    }

    @GetMapping("/health")
    public ApiResponse<Map<String, Object>> health() {
        return ApiResponse.ok(Map.of("status", "UP", "service", "yuedian-server"));
    }
}

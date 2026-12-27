package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.common.PageResult;
import com.yuedian.dto.Requests;
import com.yuedian.entity.Rider;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.RiderService;
import com.yuedian.vo.Views;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/rider")
@RequireRole(Role.RIDER)
@RequiredArgsConstructor
public class RiderController {

    private final RiderService riderService;

    @GetMapping("/profile")
    public ApiResponse<Views.RiderProfile> profile() {
        return ApiResponse.ok(riderService.profile());
    }

    @PutMapping("/profile")
    public ApiResponse<Rider> updateProfile(@Valid @RequestBody Requests.RiderProfile request) {
        return ApiResponse.ok(riderService.updateProfile(request));
    }

    @PostMapping("/submit")
    public ApiResponse<Rider> submit() {
        return ApiResponse.ok(riderService.submit());
    }

    @PostMapping("/online")
    public ApiResponse<Rider> online(@Valid @RequestBody Requests.Online request) {
        return ApiResponse.ok(riderService.online(request.online()));
    }

    @GetMapping("/hall")
    public ApiResponse<List<Views.Order>> hall() {
        return ApiResponse.ok(riderService.hall());
    }

    @GetMapping("/orders")
    public ApiResponse<PageResult<Views.Order>> orders(@RequestParam(required = false) String status,
                                                        @RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(riderService.orders(status, page, size));
    }

    @GetMapping("/orders/{orderNo}")
    public ApiResponse<Views.Order> order(@PathVariable String orderNo) {
        return ApiResponse.ok(riderService.detail(orderNo));
    }

    @PostMapping("/orders/{orderNo}/accept")
    public ApiResponse<Views.Order> accept(@PathVariable String orderNo) {
        return ApiResponse.ok(riderService.accept(orderNo));
    }

    @PostMapping("/orders/{orderNo}/complete")
    public ApiResponse<Views.Order> complete(@PathVariable String orderNo) {
        return ApiResponse.ok(riderService.complete(orderNo));
    }

    @GetMapping("/stats")
    public ApiResponse<Map<String, Object>> stats() {
        return ApiResponse.ok(riderService.stats());
    }
}

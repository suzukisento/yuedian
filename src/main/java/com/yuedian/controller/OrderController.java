package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.common.PageResult;
import com.yuedian.dto.Requests;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.security.UserContext;
import com.yuedian.service.OrderService;
import com.yuedian.vo.Views;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
@RequireRole(Role.USER)
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping("/preview")
    public ApiResponse<Views.Preview> preview(@Valid @RequestBody Requests.OrderCreate request) {
        return ApiResponse.ok(orderService.preview(UserContext.userId(), request.merchantId(),
                request.addressId(), request.userCouponId(), request.remark(), request.deliveryType()));
    }

    @PostMapping
    public ApiResponse<Views.Order> create(@Valid @RequestBody Requests.OrderCreate request) {
        return ApiResponse.ok(orderService.create(UserContext.userId(), request));
    }

    @GetMapping
    public ApiResponse<PageResult<Views.Order>> list(@RequestParam(required = false) String status,
                                                      @RequestParam(defaultValue = "1") long page,
                                                      @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(orderService.userOrders(UserContext.userId(), status, page, size));
    }

    @GetMapping("/{orderNo}")
    public ApiResponse<Views.Order> detail(@PathVariable String orderNo) {
        return ApiResponse.ok(orderService.userOrder(UserContext.userId(), orderNo));
    }

    @PostMapping("/{orderNo}/cancel")
    public ApiResponse<Views.Order> cancel(@PathVariable String orderNo) {
        return ApiResponse.ok(orderService.cancelByUser(UserContext.userId(), orderNo));
    }

    @PostMapping("/{orderNo}/confirm")
    public ApiResponse<Views.Order> confirm(@PathVariable String orderNo) {
        return ApiResponse.ok(orderService.confirmByUser(UserContext.userId(), orderNo));
    }
}

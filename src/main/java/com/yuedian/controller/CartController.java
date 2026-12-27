package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.dto.Requests;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.CartService;
import com.yuedian.vo.Views;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cart")
@RequireRole(Role.USER)
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public ApiResponse<Views.Cart> list(@RequestParam(required = false) Long merchantId) {
        return ApiResponse.ok(cartService.list(merchantId));
    }

    @PostMapping("/items")
    public ApiResponse<Views.Cart> add(@Valid @RequestBody Requests.CartAdd request) {
        return ApiResponse.ok(cartService.add(request));
    }

    @PutMapping("/items/{id}")
    public ApiResponse<Views.Cart> update(@PathVariable Long id,
                                           @Valid @RequestBody Requests.CartQuantity request) {
        return ApiResponse.ok(cartService.updateQuantity(id, request.quantity()));
    }

    @DeleteMapping("/items/{id}")
    public ApiResponse<Views.Cart> remove(@PathVariable Long id) {
        return ApiResponse.ok(cartService.remove(id));
    }

    @DeleteMapping
    public ApiResponse<Void> clear(@RequestParam(required = false) Long merchantId) {
        cartService.clear(merchantId);
        return ApiResponse.ok();
    }
}

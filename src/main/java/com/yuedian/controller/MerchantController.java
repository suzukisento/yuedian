package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.common.PageResult;
import com.yuedian.dto.Requests;
import com.yuedian.entity.Coupon;
import com.yuedian.entity.Merchant;
import com.yuedian.entity.MerchantCategory;
import com.yuedian.entity.Product;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.MerchantService;
import com.yuedian.vo.Views;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/merchant")
@RequireRole(Role.MERCHANT)
@RequiredArgsConstructor
public class MerchantController {

    private final MerchantService merchantService;

    @GetMapping("/profile")
    public ApiResponse<Views.MerchantProfile> profile() {
        return ApiResponse.ok(merchantService.profile());
    }

    @PutMapping("/profile")
    public ApiResponse<Merchant> updateProfile(@Valid @RequestBody Requests.MerchantProfile request) {
        return ApiResponse.ok(merchantService.updateProfile(request));
    }

    @PostMapping("/submit")
    public ApiResponse<Merchant> submit() {
        return ApiResponse.ok(merchantService.submitProfile());
    }

    @GetMapping("/dashboard")
    public ApiResponse<Views.Dashboard> dashboard() {
        return ApiResponse.ok(merchantService.dashboard());
    }

    @GetMapping("/categories")
    public ApiResponse<List<MerchantCategory>> categories() {
        return ApiResponse.ok(merchantService.categories());
    }

    @PostMapping("/categories")
    public ApiResponse<MerchantCategory> createCategory(@Valid @RequestBody Requests.Category request) {
        return ApiResponse.ok(merchantService.createCategory(request));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<MerchantCategory> updateCategory(@PathVariable Long id,
                                                         @Valid @RequestBody Requests.Category request) {
        return ApiResponse.ok(merchantService.updateCategory(id, request));
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        merchantService.deleteCategory(id);
        return ApiResponse.ok();
    }

    @GetMapping("/products")
    public ApiResponse<List<Views.ProductCard>> products(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(merchantService.products(keyword));
    }

    @GetMapping("/products/{id}")
    public ApiResponse<Views.ProductCard> product(@PathVariable Long id) {
        return ApiResponse.ok(merchantService.product(id));
    }

    @PostMapping("/products")
    public ApiResponse<Views.ProductCard> createProduct(@Valid @RequestBody Requests.ProductSave request) {
        return ApiResponse.ok(merchantService.saveProduct(null, request));
    }

    @PutMapping("/products/{id}")
    public ApiResponse<Views.ProductCard> updateProduct(@PathVariable Long id,
                                                         @Valid @RequestBody Requests.ProductSave request) {
        return ApiResponse.ok(merchantService.saveProduct(id, request));
    }

    @PatchMapping("/products/{id}/status")
    public ApiResponse<Product> toggleProduct(@PathVariable Long id, @RequestParam String status) {
        return ApiResponse.ok(merchantService.toggleProduct(id, status));
    }

    @DeleteMapping("/products/{id}")
    public ApiResponse<Void> deleteProduct(@PathVariable Long id) {
        merchantService.deleteProduct(id);
        return ApiResponse.ok();
    }

    @GetMapping("/coupons")
    public ApiResponse<List<Views.CouponInfo>> coupons() {
        return ApiResponse.ok(merchantService.coupons());
    }

    @PostMapping("/coupons")
    public ApiResponse<Coupon> createCoupon(@Valid @RequestBody Requests.CouponSave request) {
        return ApiResponse.ok(merchantService.saveCoupon(null, request));
    }

    @PutMapping("/coupons/{id}")
    public ApiResponse<Coupon> updateCoupon(@PathVariable Long id,
                                             @Valid @RequestBody Requests.CouponSave request) {
        return ApiResponse.ok(merchantService.saveCoupon(id, request));
    }

    @DeleteMapping("/coupons/{id}")
    public ApiResponse<Void> stopCoupon(@PathVariable Long id) {
        merchantService.stopCoupon(id);
        return ApiResponse.ok();
    }

    @GetMapping("/orders")
    public ApiResponse<PageResult<Views.Order>> orders(@RequestParam(required = false) String status,
                                                        @RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(merchantService.orders(status, page, size));
    }

    @GetMapping("/orders/{orderNo}")
    public ApiResponse<Views.Order> order(@PathVariable String orderNo) {
        return ApiResponse.ok(merchantService.order(orderNo));
    }

    @PostMapping("/orders/{orderNo}/accept")
    public ApiResponse<Views.Order> accept(@PathVariable String orderNo) {
        return ApiResponse.ok(merchantService.orderAction(orderNo, "accept"));
    }

    @PostMapping("/orders/{orderNo}/ready")
    public ApiResponse<Views.Order> ready(@PathVariable String orderNo) {
        return ApiResponse.ok(merchantService.orderAction(orderNo, "ready"));
    }

    @PostMapping("/orders/{orderNo}/reject")
    public ApiResponse<Views.Order> reject(@PathVariable String orderNo) {
        return ApiResponse.ok(merchantService.orderAction(orderNo, "reject"));
    }

    @PostMapping("/orders/{orderNo}/pickup")
    public ApiResponse<Views.Order> pickup(@PathVariable String orderNo) {
        return ApiResponse.ok(merchantService.orderAction(orderNo, "pickup"));
    }
}

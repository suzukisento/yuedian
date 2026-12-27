package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.common.PageResult;
import com.yuedian.dto.Requests;
import com.yuedian.entity.Merchant;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.AdminService;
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

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequireRole(Role.ADMIN)
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard() {
        return ApiResponse.ok(adminService.dashboard());
    }

    @GetMapping("/merchants")
    public ApiResponse<PageResult<Views.AdminMerchant>> merchants(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(adminService.merchants(status, keyword, page, size));
    }

    @GetMapping("/merchants/{id}")
    public ApiResponse<Views.AdminMerchant> merchant(@PathVariable Long id) {
        return ApiResponse.ok(adminService.merchant(id));
    }

    @PostMapping("/merchants/{id}/audit")
    public ApiResponse<Views.AdminMerchant> auditMerchant(@PathVariable Long id,
                                                           @Valid @RequestBody Requests.Audit request) {
        return ApiResponse.ok(adminService.auditMerchant(id, request));
    }

    @PostMapping("/merchants/{id}/status")
    public ApiResponse<Merchant> updateMerchantStatus(@PathVariable Long id,
                                                      @Valid @RequestBody Requests.Status request) {
        return ApiResponse.ok(adminService.updateMerchantStatus(id, request.status()));
    }

    @GetMapping("/users")
    public ApiResponse<PageResult<Views.UserInfo>> users(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(adminService.users(keyword, status, page, size));
    }

    @PostMapping("/users/{id}/status")
    public ApiResponse<Views.UserInfo> updateUserStatus(@PathVariable Long id,
                                                         @Valid @RequestBody Requests.Status request) {
        var user = adminService.updateUserStatus(id, request.status());
        return ApiResponse.ok(new Views.UserInfo(user.getId(), user.getUsername(), user.getNickname(),
                user.getPhone(), user.getAvatar(), user.getRole(), user.getStatus()));
    }

    @DeleteMapping("/users/{id}")
    public ApiResponse<Void> deleteUser(@PathVariable Long id) {
        adminService.deleteUser(id);
        return ApiResponse.ok();
    }

    @GetMapping("/admins")
    public ApiResponse<PageResult<Views.AdminAccount>> admins(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(adminService.admins(keyword, status, page, size));
    }

    @PostMapping("/admins")
    public ApiResponse<Views.AdminAccount> createAdmin(@Valid @RequestBody Requests.AdminCreate request) {
        return ApiResponse.ok(adminService.createAdmin(request));
    }

    @PutMapping("/admins/{id}")
    public ApiResponse<Views.AdminAccount> updateAdmin(@PathVariable Long id,
                                                        @RequestBody Requests.AdminUpdate request) {
        return ApiResponse.ok(adminService.updateAdmin(id, request));
    }

    @PostMapping("/admins/{id}/status")
    public ApiResponse<Views.AdminAccount> updateAdminStatus(@PathVariable Long id,
                                                              @Valid @RequestBody Requests.Status request) {
        return ApiResponse.ok(adminService.updateAdminStatus(id, request.status()));
    }

    @PostMapping("/admins/{id}/reset-password")
    public ApiResponse<Void> resetAdminPassword(@PathVariable Long id,
                                                 @Valid @RequestBody Requests.PasswordReset request) {
        adminService.resetAdminPassword(id, request);
        return ApiResponse.ok();
    }

    @PostMapping("/accounts/{id}/reset-password")
    public ApiResponse<Void> resetAccountPassword(@PathVariable Long id,
                                                  @Valid @RequestBody Requests.PasswordReset request) {
        adminService.resetAccountPassword(id, request);
        return ApiResponse.ok();
    }

    @GetMapping("/riders")
    public ApiResponse<PageResult<Views.AdminRider>> riders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(adminService.riders(status, keyword, page, size));
    }

    @PostMapping("/riders/{id}/audit")
    public ApiResponse<Views.AdminRider> auditRider(@PathVariable Long id,
                                                     @Valid @RequestBody Requests.Audit request) {
        return ApiResponse.ok(adminService.auditRider(id, request));
    }

    @GetMapping("/products")
    public ApiResponse<PageResult<Views.AdminProduct>> products(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long merchantId,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(adminService.products(keyword, merchantId, page, size));
    }

    @GetMapping("/orders")
    public ApiResponse<PageResult<Views.Order>> orders(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size) {
        return ApiResponse.ok(adminService.orders(status, keyword, page, size));
    }

    @PostMapping("/orders/{orderNo}/cancel")
    public ApiResponse<Views.Order> cancelOrder(@PathVariable String orderNo,
                                                @RequestBody(required = false) Requests.CancelOrder request) {
        return ApiResponse.ok(adminService.cancelOrder(orderNo,
                request == null ? new Requests.CancelOrder(null) : request));
    }

    @GetMapping("/coupons")
    public ApiResponse<List<Views.CouponInfo>> coupons() {
        return ApiResponse.ok(adminService.coupons());
    }
}

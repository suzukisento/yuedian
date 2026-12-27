package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.dto.Requests;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.AdminPermissionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin/permissions")
@RequiredArgsConstructor
@RequireRole(Role.ADMIN)
public class AdminPermissionController {

    private final AdminPermissionService permissionService;

    @GetMapping
    public ApiResponse<Map<String, Object>> overview() {
        return ApiResponse.ok(permissionService.accessOverview());
    }

    @PutMapping("/{id}")
    public ApiResponse<Void> update(@PathVariable Long id,
                                    @RequestBody Requests.PermissionsUpdate request) {
        permissionService.updatePermissions(id, request.permissions());
        return ApiResponse.ok();
    }
}

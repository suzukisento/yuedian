package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.dto.Requests;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.StorageService;
import com.yuedian.vo.Views;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/storage")
@RequireRole(Role.ADMIN)
@RequiredArgsConstructor
public class StorageController {

    private final StorageService storageService;

    @GetMapping
    public ApiResponse<Views.StorageOverview> overview() {
        return ApiResponse.ok(storageService.overview());
    }

    @PutMapping("/{provider}")
    public ApiResponse<Views.StorageConfigView> save(@PathVariable String provider,
                                                      @RequestBody Requests.StorageConfigInput input) {
        return ApiResponse.ok(storageService.save(provider, input));
    }

    @PostMapping("/{provider}/test")
    public ApiResponse<Views.StorageTestResult> test(@PathVariable String provider,
                                                      @RequestBody(required = false) Requests.StorageConfigInput input) {
        return ApiResponse.ok(storageService.test(provider, input));
    }

    @PostMapping("/activate")
    public ApiResponse<Views.StorageConfigView> activate(@Valid @RequestBody Requests.StorageProviderInput input) {
        return ApiResponse.ok(storageService.activate(input.provider()));
    }
}

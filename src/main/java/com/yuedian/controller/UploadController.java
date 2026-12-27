package com.yuedian.controller;

import com.yuedian.common.ApiResponse;
import com.yuedian.security.RequireRole;
import com.yuedian.security.Role;
import com.yuedian.service.UploadService;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/uploads")
@RequireRole({Role.USER, Role.MERCHANT, Role.RIDER, Role.ADMIN})
@RequiredArgsConstructor
public class UploadController {

    private final UploadService uploadService;

    @PostMapping("/image")
    public ApiResponse<Views.UploadResult> upload(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(uploadService.saveImage(file));
    }
}

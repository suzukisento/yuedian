package com.yuedian.service;

import com.yuedian.common.BizException;
import com.yuedian.vo.Views;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UploadService {

    private static final Set<String> ALLOWED = Set.of("jpg", "jpeg", "png", "webp", "gif");

    private final StorageService storageService;

    public Views.UploadResult saveImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BizException("请选择要上传的图片");
        }
        String original = StringUtils.cleanPath(file.getOriginalFilename() == null ? "image.jpg"
                : file.getOriginalFilename());
        String extension = extension(original);
        if (!ALLOWED.contains(extension)) {
            throw new BizException("仅支持 jpg、png、webp、gif 格式的图片");
        }
        String contentType = file.getContentType();
        if (contentType != null && !contentType.startsWith("image/")) {
            throw new BizException("上传文件不是图片");
        }
        if (!StringUtils.hasText(contentType)) {
            contentType = "image/jpeg";
        }
        String datePath = LocalDate.now().format(DateTimeFormatter.ofPattern("yyyy/MM"));
        String filename = UUID.randomUUID().toString().replace("-", "") + "." + extension;
        String url = storageService.upload(file, datePath + "/" + filename, contentType);
        return new Views.UploadResult(url, original, file.getSize());
    }

    private String extension(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }
}

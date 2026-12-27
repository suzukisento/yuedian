package com.yuedian.service;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.ObjectMetadata;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yuedian.common.BizException;
import com.yuedian.dto.Requests;
import com.yuedian.entity.StorageConfig;
import com.yuedian.mapper.StorageConfigMapper;
import com.yuedian.security.UserContext;
import com.yuedian.storage.StorageProvider;
import com.yuedian.storage.StorageSecretCipher;
import com.yuedian.vo.Views;
import io.minio.BucketExistsArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class StorageService {

    private final StorageConfigMapper configMapper;
    private final StorageSecretCipher secretCipher;

    @Value("${app.upload.dir}")
    private String defaultLocalDir;

    @Value("${app.upload.public-path}")
    private String localPublicPath;

    @Value("${app.storage.test-object-prefix:.yuedian-storage-test/}")
    private String testObjectPrefix;

    public Views.StorageOverview overview() {
        ensureDefaults();
        List<StorageConfig> configs = configMapper.selectList(Wrappers.<StorageConfig>lambdaQuery()
                .orderByAsc(StorageConfig::getId));
        String activeProvider = configs.stream()
                .filter(c -> Integer.valueOf(1).equals(c.getActiveFlag()))
                .map(StorageConfig::getProvider)
                .findFirst().orElse(StorageProvider.LOCAL.name());
        return new Views.StorageOverview(activeProvider, configs.stream().map(this::toView).toList());
    }

    @Transactional
    public Views.StorageConfigView save(String provider, Requests.StorageConfigInput input) {
        StorageProvider type = StorageProvider.parse(provider);
        StorageConfig config = find(type.name());
        if (config == null) {
            config = new StorageConfig();
            config.setProvider(type.name());
            config.setActiveFlag(0);
            config.setProvider(type.name());
        }
        applyInput(config, input);
        config.setLastTestStatus("UNTESTED");
        config.setLastTestMessage("配置已更新，请重新测试连接");
        config.setUpdatedBy(UserContext.userId());
        validate(config);
        if (config.getId() == null) {
            configMapper.insert(config);
        } else {
            configMapper.updateById(config);
        }
        return toView(config);
    }

    @Transactional
    public Views.StorageTestResult test(String provider, Requests.StorageConfigInput input) {
        StorageProvider type = StorageProvider.parse(provider);
        StorageConfig saved = find(type.name());
        StorageConfig target = new StorageConfig();
        if (saved != null) {
            copy(saved, target);
        } else {
            target.setProvider(type.name());
            target.setActiveFlag(0);
        }
        if (input != null) {
            applyInput(target, input);
        }
        Views.StorageTestResult result = performTest(target);
        if (saved != null) {
            saved.setLastTestStatus(result.success() ? "SUCCESS" : "FAILED");
            saved.setLastTestMessage(result.message());
            saved.setLastTestAt(LocalDateTime.now());
            configMapper.updateById(saved);
        }
        return result;
    }

    @Transactional
    public Views.StorageConfigView activate(String provider) {
        StorageProvider type = StorageProvider.parse(provider);
        StorageConfig config = find(type.name());
        if (config == null) {
            throw new BizException("请先保存存储配置");
        }
        validate(config);
        Views.StorageTestResult testResult = performTest(config);
        config.setLastTestStatus(testResult.success() ? "SUCCESS" : "FAILED");
        config.setLastTestMessage(testResult.message());
        config.setLastTestAt(LocalDateTime.now());
        configMapper.updateById(config);
        if (!testResult.success()) {
            throw new BizException("存储连接测试未通过，不能启用：" + testResult.message());
        }
        configMapper.update(null, Wrappers.<StorageConfig>lambdaUpdate()
                .set(StorageConfig::getActiveFlag, 0));
        config.setActiveFlag(1);
        configMapper.updateById(config);
        return toView(config);
    }

    /**
     * 将文件写入当前启用的存储。relativeKey 由上传服务生成，例如 2026/11/uuid.jpg。
     */
    public String upload(MultipartFile file, String relativeKey, String contentType) {
        StorageConfig config = activeConfig();
        StorageProvider provider = StorageProvider.parse(config.getProvider());
        if (provider == StorageProvider.LOCAL) {
            return writeLocal(config, file, relativeKey);
        }
        String secret = secretCipher.decrypt(config.getSecretKey());
        String objectKey = joinKey(config.getPathPrefix(), relativeKey);
        try (InputStream input = file.getInputStream()) {
            if (provider == StorageProvider.MINIO) {
                MinioClient client = minioClient(config, secret);
                client.putObject(PutObjectArgs.builder()
                        .bucket(config.getBucket())
                        .object(objectKey)
                        .stream(input, file.getSize(), -1)
                        .contentType(contentType)
                        .build());
            } else if (provider == StorageProvider.OSS) {
                OSS client = ossClient(config, secret);
                try {
                    ObjectMetadata metadata = new ObjectMetadata();
                    metadata.setContentLength(file.getSize());
                    metadata.setContentType(contentType);
                    client.putObject(config.getBucket(), objectKey, input, metadata);
                } finally {
                    client.shutdown();
                }
            }
            return publicUrl(config, objectKey);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            log.error("Object storage upload failed, provider={}", provider, e);
            throw new BizException("对象存储上传失败：" + rootMessage(e));
        }
    }

    public Path localStorageRoot() {
        StorageConfig local = find(StorageProvider.LOCAL.name());
        String dir = local == null ? defaultLocalDir : localDir(local);
        return Paths.get(dir).toAbsolutePath().normalize();
    }

    public StorageConfig activeConfig() {
        StorageConfig config = configMapper.selectOne(Wrappers.<StorageConfig>lambdaQuery()
                .eq(StorageConfig::getActiveFlag, 1)
                .last("limit 1"));
        if (config != null) {
            return config;
        }
        ensureDefaults();
        config = configMapper.selectOne(Wrappers.<StorageConfig>lambdaQuery()
                .eq(StorageConfig::getProvider, StorageProvider.LOCAL.name())
                .last("limit 1"));
        if (config == null) {
            throw new BizException("未配置可用的对象存储");
        }
        return config;
    }

    private Views.StorageTestResult performTest(StorageConfig config) {
        long start = System.currentTimeMillis();
        String message;
        boolean success = true;
        try {
            validate(config);
            StorageProvider provider = StorageProvider.parse(config.getProvider());
            if (provider == StorageProvider.LOCAL) {
                testLocal(config);
                message = "本地存储可读写，目录：" + localDir(config);
            } else {
                String secret = secretCipher.decrypt(config.getSecretKey());
                String testKey = joinKey(config.getPathPrefix(), testObjectPrefix + "probe-" + UUID.randomUUID() + ".txt");
                byte[] payload = "yuedian storage connectivity test".getBytes(StandardCharsets.UTF_8);
                if (provider == StorageProvider.MINIO) {
                    MinioClient client = minioClient(config, secret);
                    boolean exists = client.bucketExists(BucketExistsArgs.builder()
                            .bucket(config.getBucket()).build());
                    if (!exists) {
                        throw new BizException("Bucket 不存在：" + config.getBucket());
                    }
                    client.putObject(PutObjectArgs.builder()
                            .bucket(config.getBucket())
                            .object(testKey)
                            .stream(new ByteArrayInputStream(payload), payload.length, -1)
                            .contentType("text/plain")
                            .build());
                    client.removeObject(RemoveObjectArgs.builder()
                            .bucket(config.getBucket()).object(testKey).build());
                    message = "MinIO 连接成功，Bucket：" + config.getBucket();
                } else {
                    OSS client = ossClient(config, secret);
                    try {
                        if (!client.doesBucketExist(config.getBucket())) {
                            throw new BizException("Bucket 不存在：" + config.getBucket());
                        }
                        ObjectMetadata metadata = new ObjectMetadata();
                        metadata.setContentLength(payload.length);
                        metadata.setContentType("text/plain");
                        client.putObject(config.getBucket(), testKey, new ByteArrayInputStream(payload), metadata);
                        client.deleteObject(config.getBucket(), testKey);
                    } finally {
                        client.shutdown();
                    }
                    message = "阿里云 OSS 连接成功，Bucket：" + config.getBucket();
                }
            }
        } catch (Exception e) {
            success = false;
            message = rootMessage(e);
            log.warn("Storage test failed, provider={}, reason={}", config.getProvider(), message);
        }
        return new Views.StorageTestResult(success, config.getProvider(), message,
                System.currentTimeMillis() - start);
    }

    private String writeLocal(StorageConfig config, MultipartFile file, String relativeKey) {
        Path root = Paths.get(localDir(config)).toAbsolutePath().normalize();
        Path target = root.resolve(relativeKey).normalize();
        if (!target.startsWith(root)) {
            throw new BizException("非法的文件路径");
        }
        try (InputStream input = file.getInputStream()) {
            Files.createDirectories(target.getParent());
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
            return localPublicPath + "/" + relativeKey.replace('\\', '/');
        } catch (Exception e) {
            log.error("Local storage upload failed", e);
            throw new BizException("本地图片保存失败，请重试");
        }
    }

    private void testLocal(StorageConfig config) throws Exception {
        Path root = Paths.get(localDir(config)).toAbsolutePath().normalize();
        Files.createDirectories(root);
        Path probe = root.resolve(testObjectPrefix + "probe-" + UUID.randomUUID() + ".txt").normalize();
        if (!probe.startsWith(root)) {
            throw new BizException("本地存储目录不合法");
        }
        Files.createDirectories(probe.getParent());
        Files.writeString(probe, "yuedian storage test", StandardCharsets.UTF_8);
        Files.deleteIfExists(probe);
    }

    private void validate(StorageConfig config) {
        StorageProvider provider = StorageProvider.parse(config.getProvider());
        if (provider == StorageProvider.LOCAL) {
            if (!StringUtils.hasText(config.getLocalDir())) {
                config.setLocalDir(defaultLocalDir);
            }
            return;
        }
        if (!StringUtils.hasText(config.getEndpoint())) {
            throw new BizException("请填写 Endpoint");
        }
        if (!StringUtils.hasText(config.getBucket())) {
            throw new BizException("请填写 Bucket");
        }
        if (!StringUtils.hasText(config.getAccessKey())) {
            throw new BizException("请填写 AccessKey");
        }
        if (!StringUtils.hasText(config.getSecretKey())) {
            throw new BizException("请填写 SecretKey");
        }
        if (!StringUtils.hasText(config.getPathPrefix())) {
            config.setPathPrefix("uploads");
        }
    }

    private void applyInput(StorageConfig config, Requests.StorageConfigInput input) {
        if (input == null) {
            return;
        }
        config.setEndpoint(trimToNull(input.endpoint()));
        config.setRegion(trimToNull(input.region()));
        config.setBucket(trimToNull(input.bucket()));
        if (StringUtils.hasText(input.accessKey())) {
            config.setAccessKey(input.accessKey().trim());
        }
        if (StringUtils.hasText(input.secretKey()) && !input.secretKey().startsWith("******")) {
            config.setSecretKey(secretCipher.encrypt(input.secretKey()));
        }
        config.setPublicBaseUrl(trimToNull(input.publicBaseUrl()));
        config.setPathPrefix(StringUtils.hasText(input.pathPrefix())
                ? trimSlashes(input.pathPrefix()) : "uploads");
        config.setLocalDir(StringUtils.hasText(input.localDir()) ? input.localDir().trim() : defaultLocalDir);
    }

    private MinioClient minioClient(StorageConfig config, String secret) {
        String endpoint = config.getEndpoint();
        if (!endpoint.startsWith("http://") && !endpoint.startsWith("https://")) {
            endpoint = "http://" + endpoint;
        }
        return MinioClient.builder()
                .endpoint(endpoint)
                .credentials(config.getAccessKey(), secret)
                .build();
    }

    private OSS ossClient(StorageConfig config, String secret) {
        String endpoint = config.getEndpoint();
        if (!endpoint.startsWith("http://") && !endpoint.startsWith("https://")) {
            endpoint = "https://" + endpoint;
        }
        return new OSSClientBuilder().build(endpoint, config.getAccessKey(), secret);
    }

    private String publicUrl(StorageConfig config, String objectKey) {
        String base = config.getPublicBaseUrl();
        if (StringUtils.hasText(base)) {
            return trimSlashes(base) + "/" + objectKey;
        }
        StorageProvider provider = StorageProvider.parse(config.getProvider());
        if (provider == StorageProvider.MINIO) {
            String endpoint = config.getEndpoint();
            if (!endpoint.startsWith("http://") && !endpoint.startsWith("https://")) {
                endpoint = "http://" + endpoint;
            }
            return trimSlashes(endpoint) + "/" + config.getBucket() + "/" + objectKey;
        }
        String endpoint = config.getEndpoint();
        String scheme = endpoint.startsWith("http://") ? "http" : "https";
        String host = endpoint.replaceFirst("^https?://", "").replaceAll("/+$", "");
        return scheme + "://" + config.getBucket() + "." + host + "/" + objectKey;
    }

    private Views.StorageConfigView toView(StorageConfig config) {
        return new Views.StorageConfigView(config.getProvider(), config.getEndpoint(), config.getRegion(),
                config.getBucket(), config.getAccessKey(), StringUtils.hasText(config.getSecretKey()),
                config.getPublicBaseUrl(), config.getPathPrefix(),
                StringUtils.hasText(config.getLocalDir()) ? config.getLocalDir() : defaultLocalDir,
                Integer.valueOf(1).equals(config.getActiveFlag()),
                config.getLastTestStatus(), config.getLastTestMessage(), config.getLastTestAt());
    }

    private void ensureDefaults() {
        for (StorageProvider provider : StorageProvider.values()) {
            if (find(provider.name()) == null) {
                StorageConfig config = new StorageConfig();
                config.setProvider(provider.name());
                config.setActiveFlag(provider == StorageProvider.LOCAL ? 1 : 0);
                config.setPathPrefix("uploads");
                config.setLocalDir(defaultLocalDir);
                config.setLastTestStatus(provider == StorageProvider.LOCAL ? "SUCCESS" : null);
                config.setLastTestMessage(provider == StorageProvider.LOCAL ? "本地存储可用" : null);
                config.setUpdatedBy(1L);
                configMapper.insert(config);
            }
        }
        Long activeCount = configMapper.selectCount(Wrappers.<StorageConfig>lambdaQuery()
                .eq(StorageConfig::getActiveFlag, 1));
        if (activeCount == 0) {
            StorageConfig local = find(StorageProvider.LOCAL.name());
            if (local != null) {
                local.setActiveFlag(1);
                configMapper.updateById(local);
            }
        }
    }

    private StorageConfig find(String provider) {
        return configMapper.selectOne(Wrappers.<StorageConfig>lambdaQuery()
                .eq(StorageConfig::getProvider, provider)
                .last("limit 1"));
    }

    private void copy(StorageConfig source, StorageConfig target) {
        target.setProvider(source.getProvider());
        target.setEndpoint(source.getEndpoint());
        target.setRegion(source.getRegion());
        target.setBucket(source.getBucket());
        target.setAccessKey(source.getAccessKey());
        target.setSecretKey(source.getSecretKey());
        target.setPublicBaseUrl(source.getPublicBaseUrl());
        target.setPathPrefix(source.getPathPrefix());
        target.setLocalDir(source.getLocalDir());
        target.setActiveFlag(source.getActiveFlag());
    }

    private String localDir(StorageConfig config) {
        return StringUtils.hasText(config.getLocalDir()) ? config.getLocalDir() : defaultLocalDir;
    }

    private String joinKey(String prefix, String relativeKey) {
        String cleanPrefix = trimSlashes(prefix);
        String cleanKey = relativeKey.replace('\\', '/').replaceAll("^/+", "");
        return StringUtils.hasText(cleanPrefix) ? cleanPrefix + "/" + cleanKey : cleanKey;
    }

    private String trimSlashes(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().replaceAll("^/+", "").replaceAll("/+$", "");
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim().replaceAll("/+$", "") : null;
    }

    private String rootMessage(Exception e) {
        Throwable current = e;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        if (!StringUtils.hasText(message)) {
            message = e.getClass().getSimpleName();
        }
        return message.length() > 450 ? message.substring(0, 450) : message;
    }
}

package com.yuedian.storage;

import com.yuedian.common.BizException;

import java.util.Locale;

public enum StorageProvider {
    LOCAL,
    MINIO,
    OSS;

    public static StorageProvider parse(String value) {
        try {
            return StorageProvider.valueOf(value.toUpperCase(Locale.ROOT));
        } catch (Exception e) {
            throw new BizException("不支持的存储类型：" + value);
        }
    }
}

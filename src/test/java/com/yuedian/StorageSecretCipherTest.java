package com.yuedian;

import com.yuedian.storage.StorageSecretCipher;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StorageSecretCipherTest {

    @Test
    void encryptsAndDecryptsWithoutStoringPlaintext() {
        StorageSecretCipher cipher = new StorageSecretCipher("unit-test-storage-secret-key");
        String plaintext = "minio-secret-123456";
        String encrypted = cipher.encrypt(plaintext);

        assertThat(encrypted).startsWith("v1:");
        assertThat(encrypted).doesNotContain(plaintext);
        assertThat(cipher.decrypt(encrypted)).isEqualTo(plaintext);

        StorageSecretCipher another = new StorageSecretCipher("another-secret-key");
        assertThat(another.encrypt(plaintext)).isNotEqualTo(encrypted);
    }
}

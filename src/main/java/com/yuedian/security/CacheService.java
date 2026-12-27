package com.yuedian.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Redis-backed cache with a process-local fallback. The fallback keeps local demo and
 * integration tests running when Redis is not installed; production should keep Redis on.
 */
@Slf4j
@Service
public class CacheService {

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final boolean redisEnabled;
    private final Map<String, LocalValue> local = new ConcurrentHashMap<>();

    public CacheService(StringRedisTemplate redis,
                        ObjectMapper objectMapper,
                        @Value("${app.cache.enabled:true}") boolean redisEnabled) {
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.redisEnabled = redisEnabled;
    }

    public <T> T get(String key, Class<T> type) {
        if (redisEnabled) {
            try {
                String value = redis.opsForValue().get(key);
                if (value != null) {
                    return objectMapper.readValue(value, type);
                }
            } catch (Exception e) {
                log.debug("Redis read failed, using local fallback: {}", e.getMessage());
            }
        }
        LocalValue value = local.get(key);
        if (value == null || value.expiresAt() < System.currentTimeMillis()) {
            local.remove(key);
            return null;
        }
        try {
            return objectMapper.readValue(value.json(), type);
        } catch (Exception e) {
            return null;
        }
    }

    public void put(String key, Object value, Duration ttl) {
        String json;
        try {
            json = objectMapper.writeValueAsString(value);
        } catch (Exception e) {
            return;
        }
        if (redisEnabled) {
            try {
                redis.opsForValue().set(key, json, ttl);
            } catch (Exception e) {
                log.debug("Redis write failed, using local fallback: {}", e.getMessage());
            }
        }
        local.put(key, new LocalValue(json, System.currentTimeMillis() + ttl.toMillis()));
    }

    public boolean setIfAbsent(String key, Duration ttl) {
        if (redisEnabled) {
            try {
                Boolean success = redis.opsForValue().setIfAbsent(key, "1", ttl);
                return Boolean.TRUE.equals(success);
            } catch (Exception e) {
                log.debug("Redis lock failed, using local fallback: {}", e.getMessage());
            }
        }
        long now = System.currentTimeMillis();
        local.entrySet().removeIf(entry -> entry.getValue().expiresAt() < now);
        return local.putIfAbsent(key, new LocalValue("1", now + ttl.toMillis())) == null;
    }

    public void delete(String key) {
        if (redisEnabled) {
            try {
                redis.delete(key);
            } catch (Exception e) {
                log.debug("Redis delete failed: {}", e.getMessage());
            }
        }
        local.remove(key);
    }

    public void blacklistToken(String token, long seconds) {
        put("auth:blacklist:" + sha256(token), "1", Duration.ofSeconds(Math.max(seconds, 1)));
    }

    public boolean isTokenBlacklisted(String token) {
        return get("auth:blacklist:" + sha256(token), String.class) != null;
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            return Integer.toHexString(input.hashCode());
        }
    }

    private record LocalValue(String json, long expiresAt) {
    }
}

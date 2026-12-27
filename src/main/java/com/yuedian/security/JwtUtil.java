package com.yuedian.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import java.util.UUID;

@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expireSeconds;

    public JwtUtil(@Value("${app.jwt.secret}") String secret,
                   @Value("${app.jwt.expire-seconds}") long expireSeconds) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalStateException("JWT secret must contain at least 32 characters");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expireSeconds = expireSeconds;
    }

    public String generateWechatBindToken(WechatBindData data) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject("wechat-bind")
                .claim("type", "wechat_bind")
                .claim("openid", data.openid())
                .claim("role", data.role().name())
                .claim("nickname", data.nickname() == null ? "" : data.nickname())
                .claim("avatar", data.avatar() == null ? "" : data.avatar())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(600)));
        if (data.existingUserId() != null) {
            builder.claim("uid", data.existingUserId());
        }
        return builder.signWith(key).compact();
    }

    public WechatBindData parseWechatBindToken(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();
        if (!"wechat_bind".equals(claims.get("type", String.class))) {
            throw new IllegalArgumentException("invalid bind token");
        }
        Object uidClaim = claims.get("uid");
        Long uid = uidClaim instanceof Number number ? number.longValue() : null;
        return new WechatBindData(
                claims.get("openid", String.class),
                Role.valueOf(claims.get("role", String.class)),
                claims.get("nickname", String.class),
                claims.get("avatar", String.class),
                uid
        );
    }

    public String generate(UserPrincipal principal) {
        Instant now = Instant.now();
        return Jwts.builder()
                .id(UUID.randomUUID().toString())
                .subject(String.valueOf(principal.id()))
                .claim("username", principal.username())
                .claim("role", principal.role().name())
                .claim("ver", principal.tokenVersion())
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expireSeconds)))
                .signWith(key)
                .compact();
    }

    public UserPrincipal parse(String token) {
        Claims claims = Jwts.parser().verifyWith(key).build()
                .parseSignedClaims(token).getPayload();
        Integer version = claims.get("ver", Integer.class);
        return new UserPrincipal(
                Long.valueOf(claims.getSubject()),
                claims.get("username", String.class),
                Role.valueOf(claims.get("role", String.class)),
                version == null ? 0 : version
        );
    }

    public long getExpireSeconds() {
        return expireSeconds;
    }
}

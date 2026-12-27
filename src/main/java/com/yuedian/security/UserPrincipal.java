package com.yuedian.security;

public record UserPrincipal(Long id, String username, Role role, int tokenVersion) {
}

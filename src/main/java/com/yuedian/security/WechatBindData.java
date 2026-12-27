package com.yuedian.security;

public record WechatBindData(
        String openid,
        Role role,
        String nickname,
        String avatar,
        Long existingUserId
) {
}

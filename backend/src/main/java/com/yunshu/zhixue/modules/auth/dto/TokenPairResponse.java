package com.yunshu.zhixue.modules.auth.dto;

import com.yunshu.zhixue.security.JwtService;

/** 双令牌响应（04 §2.2）。 */
public record TokenPairResponse(
        String accessToken,
        String refreshToken,
        long accessExpiresIn,
        long refreshExpiresIn
) {

    public static TokenPairResponse of(JwtService.TokenPair pair) {
        return new TokenPairResponse(
                pair.accessToken(),
                pair.refreshToken(),
                pair.accessExpiresIn(),
                pair.refreshExpiresIn());
    }
}

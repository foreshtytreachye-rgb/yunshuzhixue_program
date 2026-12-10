package com.yunshu.zhixue.security;

/** 双端 token 域（D13）：aud 取值互不通用。 */
public enum JwtAudience {
    PORTAL("portal"),
    ADMIN("admin");

    private final String claim;

    JwtAudience(String claim) {
        this.claim = claim;
    }

    public String claim() {
        return claim;
    }
}

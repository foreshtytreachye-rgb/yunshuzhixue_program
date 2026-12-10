package com.yunshu.zhixue.common.util;

/** 敏感信息脱敏（接口出参展示规则）。 */
public final class MaskingUtil {

    private MaskingUtil() {
    }

    /** 13800001234 -> 138****1234 */
    public static String maskMobile(String mobile) {
        if (mobile == null || mobile.length() < 7) {
            return mobile;
        }
        return mobile.substring(0, 3) + "****" + mobile.substring(mobile.length() - 4);
    }

    /** alice@example.com -> a***@example.com */
    public static String maskEmail(String email) {
        if (email == null) {
            return null;
        }
        int at = email.indexOf('@');
        if (at <= 1) {
            return email;
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}

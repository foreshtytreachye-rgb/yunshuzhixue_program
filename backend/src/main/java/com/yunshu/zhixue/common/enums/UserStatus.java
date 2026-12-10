package com.yunshu.zhixue.common.enums;

/** 学员/后台用户状态（03 §5）。 */
public enum UserStatus {
    DISABLED(0, "已禁用"),
    ENABLED(1, "已启用");

    private final int code;
    private final String label;

    UserStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static UserStatus fromCode(int code) {
        for (UserStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知用户状态: " + code);
    }
}

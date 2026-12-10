package com.yunshu.zhixue.common.enums;

/** 性别（03 §5）：0 保密 / 1 男 / 2 女。 */
public enum Gender {
    UNKNOWN(0, "保密"),
    MALE(1, "男"),
    FEMALE(2, "女");

    private final int code;
    private final String label;

    Gender(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static Gender fromCode(int code) {
        for (Gender value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知性别: " + code);
    }
}

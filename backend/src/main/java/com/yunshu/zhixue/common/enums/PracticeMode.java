package com.yunshu.zhixue.common.enums;

/** 练习模式（03 §5）。 */
public enum PracticeMode {
    SEQUENTIAL(1, "顺序"),
    RANDOM(2, "随机");

    private final int code;
    private final String label;

    PracticeMode(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static PracticeMode fromCode(int code) {
        for (PracticeMode value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知练习模式: " + code);
    }
}

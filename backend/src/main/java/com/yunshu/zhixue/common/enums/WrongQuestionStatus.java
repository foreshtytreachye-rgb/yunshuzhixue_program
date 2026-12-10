package com.yunshu.zhixue.common.enums;

/** 错题状态（03 §5）。 */
public enum WrongQuestionStatus {
    PENDING_REVIEW(1, "待复习"),
    MASTERED(2, "已掌握");

    private final int code;
    private final String label;

    WrongQuestionStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static WrongQuestionStatus fromCode(int code) {
        for (WrongQuestionStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知错题状态: " + code);
    }
}

package com.yunshu.zhixue.common.enums;

/** 面试题状态（D3-2）。 */
public enum InterviewQuestionStatus {
    PUBLISHED(1, "已上架"),
    OFFLINE(2, "已下架");

    private final int code;
    private final String label;

    InterviewQuestionStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static InterviewQuestionStatus fromCode(int code) {
        for (InterviewQuestionStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知面试题状态: " + code);
    }
}

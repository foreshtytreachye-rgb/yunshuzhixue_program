package com.yunshu.zhixue.common.enums;

/** 题目类型（03 §5）。 */
public enum QuestionType {
    SINGLE(1, "单选"),
    MULTIPLE(2, "多选"),
    JUDGE(3, "判断"),
    SHORT_ANSWER(4, "简答");

    private final int code;
    private final String label;

    QuestionType(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static QuestionType fromCode(int code) {
        for (QuestionType value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知题目类型: " + code);
    }
}

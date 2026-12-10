package com.yunshu.zhixue.common.enums;

/** 题目状态（03 §5）：4 草稿为数据库预留值，当前不启用。 */
public enum QuestionStatus {
    PUBLISHED(1, "已上架"),
    OFFLINE(2, "已下架"),
    PENDING(3, "待审核"),
    DRAFT(4, "草稿"),
    REJECTED(5, "已驳回");

    private final int code;
    private final String label;

    QuestionStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public int code() {
        return code;
    }

    public String label() {
        return label;
    }

    public static QuestionStatus fromCode(int code) {
        for (QuestionStatus value : values()) {
            if (value.code == code) {
                return value;
            }
        }
        throw new IllegalArgumentException("未知题目状态: " + code);
    }
}

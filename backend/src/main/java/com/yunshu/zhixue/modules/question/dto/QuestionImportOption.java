package com.yunshu.zhixue.modules.question.dto;

/** 解析后的选项（key 已按非空选项列连续压缩为 A、B、C…）。 */
public record QuestionImportOption(String key, String text, boolean correct, int sortOrder) {
}

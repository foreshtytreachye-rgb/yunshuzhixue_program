package com.yunshu.zhixue.modules.interviewbank.dto;

/** 解析后的有效面试题行（学科已定位为 subjectId）。 */
public record InterviewImportParsedRow(
        int seq,
        int row,
        Long subjectId,
        String subjectName,
        String content,
        String referenceAnswer,
        String topic,
        int difficulty,
        String tags
) {
}

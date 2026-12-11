package com.yunshu.zhixue.modules.interviewbank.dto;

/** 导入预览行（A-I07，最多返回 200 行）。 */
public record InterviewImportRowPreview(
        int row,
        String subjectName,
        String content,
        String topic,
        Integer difficulty,
        String tags
) {
}

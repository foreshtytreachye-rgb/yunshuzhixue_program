package com.yunshu.zhixue.modules.question.dto;

/** 学员端题目卡片（P-B03），不含选项、答案与解析。 */
public record PortalQuestionListItem(
        Long id,
        Integer type,
        Integer difficulty,
        String content,
        String subjectName,
        String stageName,
        String tags,
        long doneCount,
        int accuracyRate
) {
}

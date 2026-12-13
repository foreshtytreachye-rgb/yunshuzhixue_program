package com.yunshu.zhixue.modules.stats.dto;

/** A-D03 学科题目分布项。 */
public record QuestionDistributionItem(
        Long subjectId,
        String subjectName,
        String themeColor,
        long questionCount
) {
}

package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/** 刷题题卡（P-P01）：不下发答案与解析；判断题 options 为空数组。 */
public record PortalPracticeQuestion(
        Long id,
        Integer type,
        Integer difficulty,
        String content,
        List<PortalQuestionOption> options,
        String subjectName,
        String stageName,
        String tags
) {
}

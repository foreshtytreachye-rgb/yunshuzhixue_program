package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/** 按学科分组的阶段字典（A-Q01）。 */
public record QuestionStageGroup(
        Long subjectId,
        String subjectName,
        List<QuestionStageOption> stages
) {
}

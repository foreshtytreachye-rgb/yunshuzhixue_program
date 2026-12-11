package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/** 题库统计卡 + 阶段字典（A-Q01）。 */
public record QuestionStatsResponse(
        long total,
        long published,
        long pending,
        long single,
        long multiple,
        long judge,
        long shortAnswer,
        List<QuestionStageGroup> stages
) {
}

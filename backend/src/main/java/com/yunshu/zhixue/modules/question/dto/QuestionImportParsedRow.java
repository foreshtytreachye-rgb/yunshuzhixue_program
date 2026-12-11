package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/** 解析后的有效题目行（学科 + 阶段已定位为 stageId）。 */
public record QuestionImportParsedRow(
        int row,
        Long stageId,
        int type,
        int difficulty,
        String content,
        String answer,
        String analysis,
        String tags,
        List<QuestionImportOption> options
) {
}

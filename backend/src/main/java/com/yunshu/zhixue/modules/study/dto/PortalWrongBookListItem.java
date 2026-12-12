package com.yunshu.zhixue.modules.study.dto;

import com.yunshu.zhixue.modules.question.dto.PortalQuestionOption;

import java.time.LocalDateTime;
import java.util.List;

/** P-W02 错题列表项（D4-28 增补学科/阶段/难度字段）。 */
public record PortalWrongBookListItem(
        Long id,
        Long questionId,
        Integer type,
        Integer difficulty,
        String content,
        Long subjectId,
        String subjectName,
        Long stageId,
        String stageName,
        List<PortalQuestionOption> options,
        String correctAnswer,
        String userAnswer,
        String analysis,
        int errorCount,
        int correctedCount,
        int status,
        LocalDateTime lastWrongAt
) {
}

package com.yunshu.zhixue.modules.interviewbank.dto;

import java.time.LocalDateTime;

/** 面试题列表行（A-I01）。 */
public record InterviewQuestionRowResponse(
        Long id,
        String content,
        Long subjectId,
        String subjectName,
        Integer difficulty,
        String topic,
        String tags,
        Integer sourceType,
        String sourceDocName,
        Integer sourceSeq,
        Integer status,
        LocalDateTime createdAt
) {
}

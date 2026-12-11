package com.yunshu.zhixue.modules.student.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 学员面试记录（A-U07）。 */
public record StudentInterviewResponse(
        Long id,
        LocalDateTime completedAt,
        String subjectName,
        Integer difficulty,
        Integer questionCount,
        BigDecimal overallScore
) {
}

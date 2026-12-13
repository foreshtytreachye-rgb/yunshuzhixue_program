package com.yunshu.zhixue.modules.interview.dto;

import java.util.List;

/** Redis 暂存的单题评分结果（P-I03 写入，P-I04 读取）。 */
public record InterviewGradeRecord(
        int order,
        double score,
        String feedback,
        boolean degraded,
        List<String> referencePoints,
        String studentAnswer,
        Integer durationSeconds
) {
}

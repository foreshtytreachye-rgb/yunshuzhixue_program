package com.yunshu.zhixue.modules.interview.dto;

import java.util.List;

/** P-I03 SSE grade 事件负载。 */
public record PortalInterviewGradeEvent(
        int order,
        double score,
        String feedback,
        boolean degraded,
        List<String> referencePoints
) {
}

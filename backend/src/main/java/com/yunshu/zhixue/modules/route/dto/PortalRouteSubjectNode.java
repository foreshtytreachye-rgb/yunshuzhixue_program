package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/**
 * 学员端学科节点（P-R01）：含无启用路线的学科，routeCount=0 时 routes 为空。
 * courseCount / completedCourseCount / progress 为该学科全部启用路线课程去重合并口径。
 */
public record PortalRouteSubjectNode(
        Long subjectId,
        String subjectName,
        String subjectIcon,
        long routeCount,
        long courseCount,
        long completedCourseCount,
        int progress,
        List<PortalRouteSummary> routes
) {
}

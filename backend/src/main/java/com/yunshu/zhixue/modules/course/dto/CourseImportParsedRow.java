package com.yunshu.zhixue.modules.course.dto;

import java.util.List;

/** 解析后的有效导入行（已解析学科、匹配已有课程）。 */
public record CourseImportParsedRow(
        int row,
        String name,
        String coverUrl,
        int durationMinutes,
        int source,
        String link,
        String bvid,
        Long primarySubjectId,
        List<Long> extraSubjectIds,
        Long existingCourseId
) {
}

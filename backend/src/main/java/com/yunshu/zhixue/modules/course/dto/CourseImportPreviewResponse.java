package com.yunshu.zhixue.modules.course.dto;

import java.util.List;

/** 导入预览响应（A-C06）：新增/覆盖更新/警告为互斥分类，行明细与警告最多 200 条。 */
public record CourseImportPreviewResponse(
        String fileName,
        long fileSize,
        int totalCount,
        int createCount,
        int updateCount,
        int warningCount,
        List<CourseImportWarning> warnings,
        List<CourseImportRow> rows,
        long referencedCourseCount,
        long referencedRouteCount,
        String previewToken
) {
}

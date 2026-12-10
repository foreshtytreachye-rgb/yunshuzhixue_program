package com.yunshu.zhixue.modules.course.dto;

/** 导入预览行（A-C06）：status = NEW / UPDATE / WARNING。 */
public record CourseImportRow(
        int row,
        String name,
        int durationMinutes,
        java.util.List<String> subjectNames,
        String status,
        String reason
) {
}

package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/** 学科课程选项响应（A-R12）。 */
public record RouteCourseOptionsResponse(
        Long subjectId,
        String subjectName,
        List<RouteCourseOption> courses
) {
}

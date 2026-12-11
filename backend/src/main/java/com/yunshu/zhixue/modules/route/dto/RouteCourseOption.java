package com.yunshu.zhixue.modules.route.dto;

/** 新建路线弹窗的学科课程选项（A-R12）。 */
public record RouteCourseOption(
        Long courseId,
        String name,
        String bvid,
        Integer durationMinutes
) {
}

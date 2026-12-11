package com.yunshu.zhixue.modules.route.dto;

/** 详情页课程行（A-R06：扁平有序数组）。 */
public record RouteCourseDetail(
        Long courseId,
        String name,
        String bvid,
        Integer durationMinutes,
        Integer sortOrder
) {
}

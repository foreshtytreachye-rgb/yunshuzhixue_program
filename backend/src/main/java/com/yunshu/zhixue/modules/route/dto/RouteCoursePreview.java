package com.yunshu.zhixue.modules.route.dto;

/** 卡片课程预览（A-R01，按学习顺序前 4 门）。 */
public record RouteCoursePreview(Long courseId, String name, String bvid, Integer durationMinutes) {
}

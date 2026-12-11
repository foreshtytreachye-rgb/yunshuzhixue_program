package com.yunshu.zhixue.modules.route.dto;

/** 候选课程（A-R11）。added = 是否已在当前路线。 */
public record RouteCourseCandidate(
        Long courseId,
        String name,
        String bvid,
        Integer durationMinutes,
        boolean added
) {
}

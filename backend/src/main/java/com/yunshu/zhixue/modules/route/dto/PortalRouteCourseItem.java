package com.yunshu.zhixue.modules.route.dto;

/** 学员端路线课程（P-R02：按 sortOrder 升序，即学习顺序）。 */
public record PortalRouteCourseItem(
        Long routeCourseId,
        Long courseId,
        String name,
        String bvid,
        Integer durationMinutes,
        Integer source,
        String coverUrl,
        boolean completed,
        Integer sortOrder
) {
}

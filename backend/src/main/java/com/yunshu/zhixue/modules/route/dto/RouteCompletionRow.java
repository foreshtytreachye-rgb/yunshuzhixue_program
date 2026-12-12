package com.yunshu.zhixue.modules.route.dto;

import java.time.LocalDateTime;

/** 学员课程完成记录行（route_course_id + completed_at）。 */
public class RouteCompletionRow {

    private Long routeCourseId;
    private LocalDateTime completedAt;

    public Long getRouteCourseId() {
        return routeCourseId;
    }

    public void setRouteCourseId(Long routeCourseId) {
        this.routeCourseId = routeCourseId;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(LocalDateTime completedAt) {
        this.completedAt = completedAt;
    }
}

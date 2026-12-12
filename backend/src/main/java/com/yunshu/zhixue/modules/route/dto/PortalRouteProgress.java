package com.yunshu.zhixue.modules.route.dto;

/** 路线最新进度（P-R03 响应，同时用于刷新路线 Tab 与路线头部）。 */
public record PortalRouteProgress(
        long courseCount,
        long completedCourseCount,
        int progress
) {
}

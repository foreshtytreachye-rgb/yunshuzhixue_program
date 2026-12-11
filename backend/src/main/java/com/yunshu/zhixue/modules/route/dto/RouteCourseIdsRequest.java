package com.yunshu.zhixue.modules.route.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** 路线课程批量操作（A-R07 添加 / A-R09 全量排序）。 */
public record RouteCourseIdsRequest(
        @NotNull(message = "课程列表不能为空")
        List<Long> courseIds
) {
}

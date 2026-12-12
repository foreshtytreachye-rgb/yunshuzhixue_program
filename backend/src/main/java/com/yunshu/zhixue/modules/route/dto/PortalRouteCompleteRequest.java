package com.yunshu.zhixue.modules.route.dto;

import jakarta.validation.constraints.NotNull;

/** 学员端标记课程完成（P-R03）。 */
public record PortalRouteCompleteRequest(
        @NotNull(message = "请指定课程")
        Long courseId
) {
}

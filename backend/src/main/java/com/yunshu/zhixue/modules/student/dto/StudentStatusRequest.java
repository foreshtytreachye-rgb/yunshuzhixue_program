package com.yunshu.zhixue.modules.student.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** 单个学员启用 / 禁用（A-U02）。 */
public record StudentStatusRequest(
        @NotNull(message = "请选择状态")
        @Min(value = 0, message = "状态取值不合法")
        @Max(value = 1, message = "状态取值不合法")
        Integer status
) {
}

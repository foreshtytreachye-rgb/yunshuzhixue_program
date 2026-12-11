package com.yunshu.zhixue.modules.student.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** 批量启用 / 禁用（A-U03）。 */
public record StudentBatchStatusRequest(
        @NotEmpty(message = "请选择学员")
        List<Long> ids,

        @NotNull(message = "请选择状态")
        @Min(value = 0, message = "状态取值不合法")
        @Max(value = 1, message = "状态取值不合法")
        Integer status
) {
}

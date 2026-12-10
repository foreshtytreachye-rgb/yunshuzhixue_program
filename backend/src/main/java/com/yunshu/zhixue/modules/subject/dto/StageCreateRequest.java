package com.yunshu.zhixue.modules.subject.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A-S07 新增阶段。 */
public record StageCreateRequest(
        @NotBlank(message = "请输入阶段名称")
        @Size(max = 50, message = "阶段名称不能超过 50 字")
        String name,
        @Size(max = 50, message = "阶段图标不能超过 50 字")
        String icon,
        @Min(value = 0, message = "排序号不能小于 0")
        Integer sortOrder
) {
}

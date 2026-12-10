package com.yunshu.zhixue.modules.subject.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A-S04 编辑学科（全量覆盖）。 */
public record SubjectUpdateRequest(
        @NotBlank(message = "请输入学科名称")
        @Size(max = 50, message = "学科名称不能超过 50 字")
        String name,
        @NotBlank(message = "请输入学科图标")
        @Size(max = 50, message = "学科图标不能超过 50 字")
        String icon,
        @NotBlank(message = "请输入学科描述")
        @Size(max = 255, message = "学科描述不能超过 255 字")
        String description,
        @Pattern(regexp = "^#[0-9a-fA-F]{6}$", message = "主题颜色格式不正确")
        String themeColor,
        @Min(value = 0, message = "排序号不能小于 0")
        Integer sortOrder
) {
}

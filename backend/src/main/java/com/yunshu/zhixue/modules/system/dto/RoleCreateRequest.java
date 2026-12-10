package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** A-L02 新增角色。 */
public record RoleCreateRequest(
        @NotBlank(message = "请输入角色名称")
        @Size(max = 50, message = "角色名称不能超过 50 字")
        String name,
        @NotBlank(message = "请输入角色编码")
        @Size(max = 50, message = "角色编码不能超过 50 字")
        @Pattern(regexp = "^[a-z][a-z0-9_]{1,49}$", message = "角色编码需为小写字母开头，仅含小写字母、数字、下划线")
        String code,
        @Size(max = 255, message = "角色描述不能超过 255 字")
        String description
) {
}

package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** A-T02 保存系统设置。 */
public record UpdateSettingsRequest(
        @NotBlank(message = "请输入平台名称")
        @Size(max = 50, message = "平台名称不能超过 50 字")
        String siteName,
        @Size(max = 255, message = "平台描述不能超过 255 字")
        String siteDescription,
        String logoUrl,
        String defaultAvatar
) {
}

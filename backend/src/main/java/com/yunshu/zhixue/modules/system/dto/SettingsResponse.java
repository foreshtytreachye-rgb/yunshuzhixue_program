package com.yunshu.zhixue.modules.system.dto;

/** 系统设置响应（A-T01~A-T03）。 */
public record SettingsResponse(
        String siteName,
        String siteDescription,
        String logoUrl,
        String defaultAvatar
) {
}

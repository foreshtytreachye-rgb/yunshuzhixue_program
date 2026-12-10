package com.yunshu.zhixue.modules.system.controller.portal;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.dto.SettingsResponse;
import com.yunshu.zhixue.modules.system.service.SystemSettingService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 学员端站点配置（P-S01，公开接口，D4-23）。 */
@RestController
@RequestMapping("/api/portal/v1/settings")
public class PortalSettingController {

    private final SystemSettingService settingService;

    public PortalSettingController(SystemSettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping
    public ApiResponse<SettingsResponse> get() {
        return ApiResponse.ok(settingService.get());
    }
}

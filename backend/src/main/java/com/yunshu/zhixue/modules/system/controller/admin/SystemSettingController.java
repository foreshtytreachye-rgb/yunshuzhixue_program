package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.system.annotation.OperationLogRecord;
import com.yunshu.zhixue.modules.system.dto.SettingsResponse;
import com.yunshu.zhixue.modules.system.dto.UpdateSettingsRequest;
import com.yunshu.zhixue.modules.system.service.SystemSettingService;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 系统设置（A-T01~A-T03）。 */
@RestController
@RequestMapping("/api/admin/v1/settings")
public class SystemSettingController {

    private final SystemSettingService settingService;

    public SystemSettingController(SystemSettingService settingService) {
        this.settingService = settingService;
    }

    @GetMapping
    public ApiResponse<SettingsResponse> get() {
        return ApiResponse.ok(settingService.get());
    }

    @PutMapping
    @RequirePermission("system:setting")
    @OperationLogRecord(action = "修改", targetType = "系统设置", targetName = "'基本信息'")
    public ApiResponse<SettingsResponse> update(@Valid @RequestBody UpdateSettingsRequest request) {
        return ApiResponse.ok(settingService.update(request));
    }

    @PostMapping("/reset")
    @RequirePermission("system:setting")
    @OperationLogRecord(action = "修改", targetType = "系统设置", targetName = "'恢复默认设置'")
    public ApiResponse<SettingsResponse> reset() {
        return ApiResponse.ok(settingService.reset());
    }
}

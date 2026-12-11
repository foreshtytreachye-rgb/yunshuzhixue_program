package com.yunshu.zhixue.modules.student.controller.portal;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.student.dto.PortalProfileResponse;
import com.yunshu.zhixue.modules.student.dto.PortalProfileUpdateRequest;
import com.yunshu.zhixue.modules.student.service.PortalProfileService;
import com.yunshu.zhixue.security.SecurityUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 学员端个人中心接口（P-M01、P-M02）。 */
@RestController
@RequestMapping("/api/portal/v1/profile")
public class PortalProfileController {

    private final PortalProfileService profileService;

    public PortalProfileController(PortalProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    public ApiResponse<PortalProfileResponse> get() {
        return ApiResponse.ok(profileService.get(SecurityUtils.requireUser().id()));
    }

    @PutMapping
    public ApiResponse<Void> update(@RequestBody PortalProfileUpdateRequest request) {
        profileService.update(SecurityUtils.requireUser().id(), request);
        return ApiResponse.ok();
    }
}

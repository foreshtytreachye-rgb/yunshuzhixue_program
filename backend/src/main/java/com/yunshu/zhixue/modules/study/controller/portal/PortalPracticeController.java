package com.yunshu.zhixue.modules.study.controller.portal;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeStartRequest;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeSubmitRequest;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeSubmitResponse;
import com.yunshu.zhixue.modules.study.service.PracticeService;
import com.yunshu.zhixue.security.SecurityUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 学员端刷题练习（P-P01、P-P02）。 */
@RestController
@RequestMapping("/api/portal/v1/practice")
public class PortalPracticeController {

    private final PracticeService practiceService;

    public PortalPracticeController(PracticeService practiceService) {
        this.practiceService = practiceService;
    }

    @PostMapping("/start")
    public ApiResponse<PortalPracticeStartResponse> start(@RequestBody PortalPracticeStartRequest request) {
        return ApiResponse.ok(practiceService.start(SecurityUtils.requireUser().id(), request));
    }

    /** practiceId 为前端生成的会话标识，后端仅作路径占位、不校验不存在性、不存储（A6）。 */
    @PostMapping("/{practiceId}/submit")
    public ApiResponse<PortalPracticeSubmitResponse> submit(
            @PathVariable String practiceId,
            @RequestBody PortalPracticeSubmitRequest request) {
        return ApiResponse.ok(practiceService.submit(SecurityUtils.requireUser().id(), request));
    }
}

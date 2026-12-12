package com.yunshu.zhixue.modules.route.controller.portal;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteCompleteRequest;
import com.yunshu.zhixue.modules.route.dto.PortalRouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteProgress;
import com.yunshu.zhixue.modules.route.dto.PortalRouteSubjectNode;
import com.yunshu.zhixue.modules.route.service.PortalRouteService;
import com.yunshu.zhixue.security.SecurityUtils;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 学员端学习路线（P-R01~P-R03）。 */
@RestController
@RequestMapping("/api/portal/v1")
public class PortalRouteController {

    private final PortalRouteService portalRouteService;

    public PortalRouteController(PortalRouteService portalRouteService) {
        this.portalRouteService = portalRouteService;
    }

    @GetMapping("/routes")
    public ApiResponse<List<PortalRouteSubjectNode>> list() {
        return ApiResponse.ok(portalRouteService.list(SecurityUtils.requireUser().id()));
    }

    @GetMapping("/routes/{id}")
    public ApiResponse<PortalRouteDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(portalRouteService.detail(SecurityUtils.requireUser().id(), id));
    }

    @PostMapping("/route-courses/{id}/complete")
    public ApiResponse<PortalRouteProgress> complete(@PathVariable Long id,
                                                     @Valid @RequestBody PortalRouteCompleteRequest request) {
        return ApiResponse.ok(portalRouteService.complete(
                SecurityUtils.requireUser().id(), id, request.courseId()));
    }
}

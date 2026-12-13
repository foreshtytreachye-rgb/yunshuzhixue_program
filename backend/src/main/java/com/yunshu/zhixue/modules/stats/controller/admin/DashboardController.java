package com.yunshu.zhixue.modules.stats.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.stats.dto.DashboardOverviewResponse;
import com.yunshu.zhixue.modules.stats.dto.QuestionDistributionResponse;
import com.yunshu.zhixue.modules.stats.dto.RecentActivityResponse;
import com.yunshu.zhixue.modules.stats.dto.UserGrowthResponse;
import com.yunshu.zhixue.modules.stats.service.DashboardService;
import com.yunshu.zhixue.security.RequirePermission;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 数据看板（A-D01~A-D04，dashboard:view）。 */
@RestController
@RequestMapping("/api/admin/v1/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(DashboardService dashboardService) {
        this.dashboardService = dashboardService;
    }

    @GetMapping("/overview")
    @RequirePermission("dashboard:view")
    public ApiResponse<DashboardOverviewResponse> overview() {
        return ApiResponse.ok(dashboardService.overview());
    }

    @GetMapping("/user-growth")
    @RequirePermission("dashboard:view")
    public ApiResponse<UserGrowthResponse> userGrowth(
            @RequestParam(defaultValue = "7") int range) {
        return ApiResponse.ok(dashboardService.userGrowth(range));
    }

    @GetMapping("/question-distribution")
    @RequirePermission("dashboard:view")
    public ApiResponse<QuestionDistributionResponse> questionDistribution() {
        return ApiResponse.ok(dashboardService.questionDistribution());
    }

    @GetMapping("/recent-activities")
    @RequirePermission("dashboard:view")
    public ApiResponse<PageResult<RecentActivityResponse>> recentActivities(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(dashboardService.recentActivities(page, pageSize));
    }
}

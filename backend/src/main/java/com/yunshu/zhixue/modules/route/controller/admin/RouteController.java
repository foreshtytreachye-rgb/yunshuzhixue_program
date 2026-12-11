package com.yunshu.zhixue.modules.route.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCandidatesResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCardResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCourseAddResult;
import com.yunshu.zhixue.modules.route.dto.RouteCourseIdsRequest;
import com.yunshu.zhixue.modules.route.dto.RouteCourseOptionsResponse;
import com.yunshu.zhixue.modules.route.dto.RouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.RouteSaveRequest;
import com.yunshu.zhixue.modules.route.dto.RouteStatusRequest;
import com.yunshu.zhixue.modules.route.dto.RouteSubjectOption;
import com.yunshu.zhixue.modules.route.service.RouteService;
import com.yunshu.zhixue.modules.system.annotation.OperationLogRecord;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 学习路线管理（A-R01~A-R12）。 */
@RestController
@RequestMapping("/api/admin/v1/routes")
public class RouteController {

    private final RouteService routeService;

    public RouteController(RouteService routeService) {
        this.routeService = routeService;
    }

    @GetMapping
    @RequirePermission("route:view")
    public ApiResponse<List<RouteCardResponse>> list() {
        return ApiResponse.ok(routeService.list());
    }

    @GetMapping("/subject-options")
    @RequirePermission("route:view")
    public ApiResponse<List<RouteSubjectOption>> subjectOptions() {
        return ApiResponse.ok(routeService.subjectOptions());
    }

    @GetMapping("/course-options")
    @RequirePermission("route:view")
    public ApiResponse<RouteCourseOptionsResponse> courseOptions(
            @RequestParam Long subjectId,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(routeService.courseOptions(subjectId, keyword));
    }

    @PostMapping
    @RequirePermission("route:add")
    @OperationLogRecord(action = "新增", targetType = "学习路线", targetName = "#request.name()")
    public ApiResponse<RouteCardResponse> create(@Valid @RequestBody RouteSaveRequest request) {
        return ApiResponse.ok(routeService.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("route:edit")
    @OperationLogRecord(action = "修改", targetType = "学习路线", targetName = "@logTarget.routeName(#id)")
    public ApiResponse<Void> update(@PathVariable Long id,
                                    @Valid @RequestBody RouteSaveRequest request) {
        routeService.update(id, request);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/status")
    @RequirePermission("route:edit")
    @OperationLogRecord(action = "禁用启用", targetType = "学习路线", targetName = "@logTarget.routeName(#id)")
    public ApiResponse<Void> updateStatus(@PathVariable Long id,
                                          @Valid @RequestBody RouteStatusRequest request) {
        routeService.updateStatus(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("route:delete")
    @OperationLogRecord(action = "删除", targetType = "学习路线", targetName = "@logTarget.routeName(#id)")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        routeService.delete(id);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/detail")
    @RequirePermission("route:view")
    public ApiResponse<RouteDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(routeService.detail(id));
    }

    @PostMapping("/{id}/courses")
    @RequirePermission("route:edit")
    @OperationLogRecord(action = "修改", targetType = "学习路线",
            targetName = "@logTarget.routeName(#id) + ' 添加课程'")
    public ApiResponse<RouteCourseAddResult> addCourses(@PathVariable Long id,
                                                        @Valid @RequestBody RouteCourseIdsRequest request) {
        return ApiResponse.ok(routeService.addCourses(id, request));
    }

    @DeleteMapping("/{id}/courses/{courseId}")
    @RequirePermission("route:edit")
    @OperationLogRecord(action = "修改", targetType = "学习路线",
            targetName = "@logTarget.routeName(#id) + ' 移除课程'")
    public ApiResponse<Void> removeCourse(@PathVariable Long id, @PathVariable Long courseId) {
        routeService.removeCourse(id, courseId);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}/courses/sort")
    @RequirePermission("route:edit")
    @OperationLogRecord(action = "修改", targetType = "学习路线",
            targetName = "@logTarget.routeName(#id) + ' 课程排序'")
    public ApiResponse<Void> sortCourses(@PathVariable Long id,
                                         @Valid @RequestBody RouteCourseIdsRequest request) {
        routeService.sortCourses(id, request);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/course-candidates")
    @RequirePermission("route:view")
    public ApiResponse<RouteCandidatesResponse> courseCandidates(
            @PathVariable Long id,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.ok(routeService.courseCandidates(id, keyword));
    }
}

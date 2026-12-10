package com.yunshu.zhixue.modules.subject.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.modules.subject.dto.SortMoveRequest;
import com.yunshu.zhixue.modules.subject.dto.StageCreateRequest;
import com.yunshu.zhixue.modules.subject.dto.StageResponse;
import com.yunshu.zhixue.modules.subject.dto.StageStatusRequest;
import com.yunshu.zhixue.modules.subject.dto.StageUpdateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectCreateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectResponse;
import com.yunshu.zhixue.modules.subject.dto.SubjectStatsResponse;
import com.yunshu.zhixue.modules.subject.dto.SubjectUpdateRequest;
import com.yunshu.zhixue.modules.subject.service.SubjectService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 学科管理（A-S01~A-S11，阶段随学科权限点）。 */
@RestController
@RequestMapping("/api/admin/v1/subjects")
public class SubjectController {

    private final SubjectService subjectService;

    public SubjectController(SubjectService subjectService) {
        this.subjectService = subjectService;
    }

    @GetMapping("/stats")
    @RequirePermission("subject:view")
    public ApiResponse<SubjectStatsResponse> stats() {
        return ApiResponse.ok(subjectService.stats());
    }

    @GetMapping
    @RequirePermission("subject:view")
    public ApiResponse<List<SubjectResponse>> list() {
        return ApiResponse.ok(subjectService.list());
    }

    @PostMapping
    @RequirePermission("subject:add")
    @OperationLogRecord(action = "新增", targetType = "学科", targetName = "#request.name()")
    public ApiResponse<SubjectResponse> create(@Valid @RequestBody SubjectCreateRequest request) {
        return ApiResponse.ok(subjectService.create(request));
    }

    @PutMapping("/sort")
    @RequirePermission("subject:edit")
    @OperationLogRecord(action = "修改", targetType = "学科",
            targetName = "@logTarget.subjectName(#request.id()) + ' 排序'")
    public ApiResponse<Void> move(@Valid @RequestBody SortMoveRequest request) {
        subjectService.move(request);
        return ApiResponse.ok();
    }

    @PutMapping("/{id}")
    @RequirePermission("subject:edit")
    @OperationLogRecord(action = "修改", targetType = "学科", targetName = "@logTarget.subjectName(#id)")
    public ApiResponse<Void> update(@PathVariable Long id,
                                    @Valid @RequestBody SubjectUpdateRequest request) {
        subjectService.update(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("subject:delete")
    @OperationLogRecord(action = "删除", targetType = "学科", targetName = "@logTarget.subjectName(#id)")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        subjectService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{subjectId}/stages")
    @RequirePermission("subject:add")
    @OperationLogRecord(action = "新增", targetType = "阶段", targetName = "#request.name()")
    public ApiResponse<StageResponse> createStage(@PathVariable Long subjectId,
                                                  @Valid @RequestBody StageCreateRequest request) {
        return ApiResponse.ok(subjectService.createStage(subjectId, request));
    }

    @PutMapping("/{subjectId}/stages/sort")
    @RequirePermission("subject:edit")
    @OperationLogRecord(action = "修改", targetType = "阶段",
            targetName = "@logTarget.stageName(#subjectId, #request.id()) + ' 排序'")
    public ApiResponse<Void> moveStage(@PathVariable Long subjectId,
                                       @Valid @RequestBody SortMoveRequest request) {
        subjectService.moveStage(subjectId, request);
        return ApiResponse.ok();
    }

    @PutMapping("/{subjectId}/stages/{id}")
    @RequirePermission("subject:edit")
    @OperationLogRecord(action = "修改", targetType = "阶段",
            targetName = "@logTarget.stageName(#subjectId, #id)")
    public ApiResponse<Void> updateStage(@PathVariable Long subjectId,
                                         @PathVariable Long id,
                                         @Valid @RequestBody StageUpdateRequest request) {
        subjectService.updateStage(subjectId, id, request);
        return ApiResponse.ok();
    }

    @PutMapping("/{subjectId}/stages/{id}/status")
    @RequirePermission("subject:edit")
    @OperationLogRecord(action = "禁用启用", targetType = "阶段",
            targetName = "@logTarget.stageName(#subjectId, #id)")
    public ApiResponse<Void> updateStageStatus(@PathVariable Long subjectId,
                                               @PathVariable Long id,
                                               @Valid @RequestBody StageStatusRequest request) {
        subjectService.updateStageStatus(subjectId, id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{subjectId}/stages/{id}")
    @RequirePermission("subject:delete")
    @OperationLogRecord(action = "删除", targetType = "阶段",
            targetName = "@logTarget.stageName(#subjectId, #id)")
    public ApiResponse<Void> deleteStage(@PathVariable Long subjectId,
                                         @PathVariable Long id) {
        subjectService.deleteStage(subjectId, id);
        return ApiResponse.ok();
    }
}

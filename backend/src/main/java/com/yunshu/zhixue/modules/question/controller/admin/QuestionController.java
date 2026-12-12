package com.yunshu.zhixue.modules.question.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.question.dto.QuestionAuditRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchAuditRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchIdsRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchResult;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchStatusRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionDetailResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionImportConfirmRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionImportPreviewResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionImportResult;
import com.yunshu.zhixue.modules.question.dto.QuestionRowResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionSaveRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionStatsResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionStatusActionRequest;
import com.yunshu.zhixue.modules.question.service.QuestionImportService;
import com.yunshu.zhixue.modules.question.service.QuestionService;
import com.yunshu.zhixue.modules.system.annotation.OperationLogRecord;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletResponse;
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
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** 题库管理（A-Q01~A-Q15）。 */
@RestController
@RequestMapping("/api/admin/v1/questions")
public class QuestionController {

    private final QuestionService questionService;
    private final QuestionImportService questionImportService;

    public QuestionController(QuestionService questionService,
                              QuestionImportService questionImportService) {
        this.questionService = questionService;
        this.questionImportService = questionImportService;
    }

    @GetMapping("/stats")
    @RequirePermission("question:view")
    public ApiResponse<QuestionStatsResponse> stats() {
        return ApiResponse.ok(questionService.stats());
    }

    @GetMapping
    @RequirePermission("question:view")
    public ApiResponse<PageResult<QuestionRowResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Long stageId,
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(questionService.list(keyword, subjectId, stageId, type, difficulty,
                status, page, pageSize));
    }

    @GetMapping("/{id}")
    @RequirePermission("question:view")
    public ApiResponse<QuestionDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(questionService.detail(id));
    }

    @PostMapping
    @RequirePermission("question:add")
    @OperationLogRecord(action = "新增", targetType = "题目",
            targetName = "@logTarget.questionText(#request.content())")
    public ApiResponse<Long> create(@Valid @RequestBody QuestionSaveRequest request) {
        return ApiResponse.ok(questionService.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("question:edit")
    @OperationLogRecord(action = "修改", targetType = "题目", targetName = "@logTarget.questionName(#id)")
    public ApiResponse<Void> update(@PathVariable Long id,
                                    @Valid @RequestBody QuestionSaveRequest request) {
        questionService.update(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("question:delete")
    @OperationLogRecord(action = "删除", targetType = "题目", targetName = "@logTarget.questionName(#id)")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        questionService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/audit")
    @RequirePermission("question:audit")
    @OperationLogRecord(action = "修改", targetType = "题目",
            targetName = "@logTarget.questionName(#id) + ' 审核'")
    public ApiResponse<Void> audit(@PathVariable Long id,
                                   @Valid @RequestBody QuestionAuditRequest request) {
        questionService.audit(id, request);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/status")
    @RequirePermission("question:edit")
    @OperationLogRecord(action = "禁用启用", targetType = "题目",
            targetName = "@logTarget.questionName(#id) + ' 上下架'")
    public ApiResponse<Void> updateStatus(@PathVariable Long id,
                                          @Valid @RequestBody QuestionStatusActionRequest request) {
        questionService.updateStatus(id, request);
        return ApiResponse.ok();
    }

    @PostMapping("/{id}/resubmit")
    @RequirePermission("question:edit")
    @OperationLogRecord(action = "修改", targetType = "题目",
            targetName = "@logTarget.questionName(#id) + ' 重新提交'")
    public ApiResponse<Void> resubmit(@PathVariable Long id) {
        questionService.resubmit(id);
        return ApiResponse.ok();
    }

    @PostMapping("/batch-status")
    @RequirePermission("question:edit")
    @OperationLogRecord(action = "禁用启用", targetType = "题目", targetName = "'批量上下架'")
    public ApiResponse<QuestionBatchResult> batchStatus(
            @Valid @RequestBody QuestionBatchStatusRequest request) {
        return ApiResponse.ok(questionService.batchStatus(request));
    }

    @PostMapping("/batch-audit")
    @RequirePermission("question:audit")
    @OperationLogRecord(action = "修改", targetType = "题目", targetName = "'批量审核'")
    public ApiResponse<QuestionBatchResult> batchAudit(
            @Valid @RequestBody QuestionBatchAuditRequest request) {
        return ApiResponse.ok(questionService.batchAudit(request));
    }

    @PostMapping("/batch-delete")
    @RequirePermission("question:delete")
    @OperationLogRecord(action = "删除", targetType = "题目", targetName = "'批量删除'")
    public ApiResponse<Void> batchDelete(@Valid @RequestBody QuestionBatchIdsRequest request) {
        questionService.batchDelete(request);
        return ApiResponse.ok();
    }

    @PostMapping("/import/preview")
    @RequirePermission("question:import")
    public ApiResponse<QuestionImportPreviewResponse> previewImport(
            @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(questionImportService.preview(file));
    }

    @PostMapping("/import/confirm")
    @RequirePermission("question:import")
    public ApiResponse<QuestionImportResult> confirmImport(
            @Valid @RequestBody QuestionImportConfirmRequest request) {
        return ApiResponse.ok(questionImportService.confirm(request.previewToken()));
    }

    @GetMapping("/import/template")
    @RequirePermission("question:import")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        byte[] data = questionImportService.buildTemplate();
        String encoded = URLEncoder.encode("题目导入模板.xlsx", StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"question_import_template.xlsx\"; filename*=UTF-8''" + encoded);
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
    }

    @GetMapping("/export")
    @RequirePermission("question:export")
    @OperationLogRecord(action = "导出", targetType = "题目", targetName = "'题目导出'")
    public void export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Long stageId,
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(required = false) Integer status,
            HttpServletResponse response) throws IOException {
        byte[] data = questionImportService.export(keyword, subjectId, stageId, type, difficulty, status);
        String filename = QuestionImportService.exportFileName();
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"questions_export.xlsx\"; filename*=UTF-8''" + encoded);
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
    }
}

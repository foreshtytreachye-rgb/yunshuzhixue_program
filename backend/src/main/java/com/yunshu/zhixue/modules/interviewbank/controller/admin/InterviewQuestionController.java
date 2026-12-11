package com.yunshu.zhixue.modules.interviewbank.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportConfirmRequest;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportPreviewResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportResult;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionDetailResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionRowResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionSaveRequest;
import com.yunshu.zhixue.modules.interviewbank.service.InterviewQuestionImportService;
import com.yunshu.zhixue.modules.interviewbank.service.InterviewQuestionService;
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

/** 面试题库管理（A-I01 ~ A-I05、A-I07、A-I08、A-I15）。 */
@RestController
@RequestMapping("/api/admin/v1/interview-questions")
public class InterviewQuestionController {

    private final InterviewQuestionService interviewQuestionService;
    private final InterviewQuestionImportService importService;

    public InterviewQuestionController(InterviewQuestionService interviewQuestionService,
                                       InterviewQuestionImportService importService) {
        this.interviewQuestionService = interviewQuestionService;
        this.importService = importService;
    }

    @GetMapping
    @RequirePermission("interviewbank:view")
    public ApiResponse<PageResult<InterviewQuestionRowResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) String topic,
            @RequestParam(required = false) Boolean unclassified,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(interviewQuestionService.list(keyword, subjectId, topic,
                unclassified, difficulty, page, pageSize));
    }

    @GetMapping("/{id}")
    @RequirePermission("interviewbank:view")
    public ApiResponse<InterviewQuestionDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(interviewQuestionService.detail(id));
    }

    @PostMapping
    @RequirePermission("interviewbank:edit")
    @OperationLogRecord(action = "新增", targetType = "面试题",
            targetName = "@logTarget.interviewQuestionText(#request.content())")
    public ApiResponse<Long> create(@Valid @RequestBody InterviewQuestionSaveRequest request) {
        return ApiResponse.ok(interviewQuestionService.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("interviewbank:edit")
    @OperationLogRecord(action = "修改", targetType = "面试题",
            targetName = "@logTarget.interviewQuestionName(#id)")
    public ApiResponse<Void> update(@PathVariable Long id,
                                    @Valid @RequestBody InterviewQuestionSaveRequest request) {
        interviewQuestionService.update(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("interviewbank:delete")
    @OperationLogRecord(action = "删除", targetType = "面试题",
            targetName = "@logTarget.interviewQuestionName(#id)")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        interviewQuestionService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/import/preview")
    @RequirePermission("interviewbank:edit")
    public ApiResponse<InterviewImportPreviewResponse> previewImport(
            @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(importService.preview(file));
    }

    @PostMapping("/import/confirm")
    @RequirePermission("interviewbank:edit")
    public ApiResponse<InterviewImportResult> confirmImport(
            @Valid @RequestBody InterviewImportConfirmRequest request) {
        return ApiResponse.ok(importService.confirm(request.previewToken()));
    }

    @GetMapping("/import/template")
    @RequirePermission("interviewbank:edit")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        byte[] data = importService.buildTemplate();
        String encoded = URLEncoder.encode("面试题导入模板.xlsx", StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"interview_question_import_template.xlsx\"; filename*=UTF-8''"
                        + encoded);
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
    }
}

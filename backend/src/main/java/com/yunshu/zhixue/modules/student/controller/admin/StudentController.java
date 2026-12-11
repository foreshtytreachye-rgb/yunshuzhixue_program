package com.yunshu.zhixue.modules.student.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.student.dto.StudentBatchIdsRequest;
import com.yunshu.zhixue.modules.student.dto.StudentBatchStatusRequest;
import com.yunshu.zhixue.modules.student.dto.StudentDetailResponse;
import com.yunshu.zhixue.modules.student.dto.StudentInterviewResponse;
import com.yunshu.zhixue.modules.student.dto.StudentRowResponse;
import com.yunshu.zhixue.modules.student.dto.StudentStatusRequest;
import com.yunshu.zhixue.modules.student.service.StudentService;
import com.yunshu.zhixue.modules.system.annotation.OperationLogRecord;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/** 学员管理（A-U01 ~ A-U08）。 */
@RestController
@RequestMapping("/api/admin/v1/students")
public class StudentController {

    private final StudentService studentService;

    public StudentController(StudentService studentService) {
        this.studentService = studentService;
    }

    @GetMapping
    @RequirePermission("student:view")
    public ApiResponse<PageResult<StudentRowResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(studentService.list(keyword, status, page, pageSize));
    }

    @PutMapping("/{id}/status")
    @RequirePermission("student:edit")
    @OperationLogRecord(action = "禁用启用", targetType = "学员", targetName = "#id")
    public ApiResponse<Void> updateStatus(@PathVariable Long id,
                                          @Valid @RequestBody StudentStatusRequest request) {
        studentService.updateStatus(id, request);
        return ApiResponse.ok();
    }

    @PutMapping("/batch-status")
    @RequirePermission("student:edit")
    @OperationLogRecord(action = "禁用启用", targetType = "学员",
            targetName = "#request.ids().size() + ' 个学员'")
    public ApiResponse<Void> batchStatus(@Valid @RequestBody StudentBatchStatusRequest request) {
        studentService.batchStatus(request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("student:delete")
    @OperationLogRecord(action = "删除", targetType = "学员", targetName = "#id")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        studentService.delete(id);
        return ApiResponse.ok();
    }

    @DeleteMapping("/batch")
    @RequirePermission("student:delete")
    @OperationLogRecord(action = "删除", targetType = "学员",
            targetName = "#request.ids().size() + ' 个学员'")
    public ApiResponse<Void> batchDelete(@Valid @RequestBody StudentBatchIdsRequest request) {
        studentService.batchDelete(request);
        return ApiResponse.ok();
    }

    @GetMapping("/{id}/detail")
    @RequirePermission("student:view")
    public ApiResponse<StudentDetailResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(studentService.detail(id));
    }

    @GetMapping("/{id}/interviews")
    @RequirePermission("student:view")
    public ApiResponse<PageResult<StudentInterviewResponse>> interviews(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "5") int pageSize) {
        return ApiResponse.ok(studentService.interviews(id, page, pageSize));
    }

    @GetMapping("/export")
    @RequirePermission("student:view")
    @OperationLogRecord(action = "导出", targetType = "学员", targetName = "'全部学员'")
    public void export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Integer status,
            HttpServletResponse response) throws IOException {
        byte[] data = studentService.export(keyword, status);
        String filename = StudentService.exportFileName();
        String encoded = URLEncoder.encode(filename, StandardCharsets.UTF_8).replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"students_export.xlsx\"; filename*=UTF-8''" + encoded);
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
    }
}

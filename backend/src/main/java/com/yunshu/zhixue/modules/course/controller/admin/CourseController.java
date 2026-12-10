package com.yunshu.zhixue.modules.course.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.course.dto.CourseImportConfirmRequest;
import com.yunshu.zhixue.modules.course.dto.CourseImportPreviewResponse;
import com.yunshu.zhixue.modules.course.dto.CourseImportResult;
import com.yunshu.zhixue.modules.course.dto.CourseResponse;
import com.yunshu.zhixue.modules.course.dto.CourseSaveRequest;
import com.yunshu.zhixue.modules.course.dto.CourseStatsResponse;
import com.yunshu.zhixue.modules.course.service.CourseService;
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

/** B 站课程库（A-C01~A-C08）。 */
@RestController
@RequestMapping("/api/admin/v1/courses")
public class CourseController {

    private final CourseService courseService;

    public CourseController(CourseService courseService) {
        this.courseService = courseService;
    }

    @GetMapping("/stats")
    @RequirePermission("course:view")
    public ApiResponse<CourseStatsResponse> stats() {
        return ApiResponse.ok(courseService.stats());
    }

    @GetMapping
    @RequirePermission("course:view")
    public ApiResponse<PageResult<CourseResponse>> list(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Integer source,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(courseService.list(keyword, subjectId, source, page, pageSize));
    }

    @PostMapping
    @RequirePermission("course:add")
    @OperationLogRecord(action = "新增", targetType = "课程", targetName = "#request.name()")
    public ApiResponse<CourseResponse> create(@Valid @RequestBody CourseSaveRequest request) {
        return ApiResponse.ok(courseService.create(request));
    }

    @PutMapping("/{id}")
    @RequirePermission("course:edit")
    @OperationLogRecord(action = "修改", targetType = "课程", targetName = "@logTarget.courseName(#id)")
    public ApiResponse<Void> update(@PathVariable Long id,
                                    @Valid @RequestBody CourseSaveRequest request) {
        courseService.update(id, request);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    @RequirePermission("course:delete")
    @OperationLogRecord(action = "删除", targetType = "课程", targetName = "@logTarget.courseName(#id)")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        courseService.delete(id);
        return ApiResponse.ok();
    }

    @PostMapping("/import/preview")
    @RequirePermission("course:add")
    public ApiResponse<CourseImportPreviewResponse> previewImport(
            @RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(courseService.previewImport(file));
    }

    @PostMapping("/import/confirm")
    @RequirePermission("course:add")
    public ApiResponse<CourseImportResult> confirmImport(
            @Valid @RequestBody CourseImportConfirmRequest request) {
        return ApiResponse.ok(courseService.confirmImport(request.previewToken()));
    }

    @GetMapping("/import/template")
    @RequirePermission("course:add")
    public void downloadTemplate(HttpServletResponse response) throws IOException {
        byte[] data = courseService.buildTemplate();
        String encoded = URLEncoder.encode("课程导入模板.xlsx", StandardCharsets.UTF_8)
                .replace("+", "%20");
        response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        response.setHeader("Content-Disposition",
                "attachment; filename=\"course_import_template.xlsx\"; filename*=UTF-8''" + encoded);
        response.setContentLength(data.length);
        response.getOutputStream().write(data);
    }
}

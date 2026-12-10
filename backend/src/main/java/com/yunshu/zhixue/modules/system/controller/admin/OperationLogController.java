package com.yunshu.zhixue.modules.system.controller.admin;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.system.annotation.OperationLogRecord;
import com.yunshu.zhixue.modules.system.dto.OperationLogResponse;
import com.yunshu.zhixue.modules.system.service.OperationLogService;
import com.yunshu.zhixue.security.RequirePermission;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.time.LocalDate;

/** 操作日志（A-G01~A-G04）。 */
@RestController
@RequestMapping("/api/admin/v1/logs")
public class OperationLogController {

    private final OperationLogService logService;

    public OperationLogController(OperationLogService logService) {
        this.logService = logService;
    }

    @GetMapping
    @RequirePermission("system:log_view")
    public ApiResponse<PageResult<OperationLogResponse>> page(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(logService.page(keyword, operationType, startDate, endDate, page, pageSize));
    }

    @GetMapping("/{id}")
    @RequirePermission("system:log_view")
    public ApiResponse<OperationLogResponse> detail(@PathVariable Long id) {
        return ApiResponse.ok(logService.detail(id));
    }

    @GetMapping("/export")
    @RequirePermission("system:log_view")
    @OperationLogRecord(action = "导出", targetType = "操作日志", targetName = "'全部日志'")
    public void export(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String operationType,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            HttpServletResponse response) throws IOException {
        logService.export(keyword, operationType, startDate, endDate, response);
    }

    /** 清空日志：内部自行写入留痕行，按 X7 不使用 @OperationLogRecord。 */
    @DeleteMapping
    @RequirePermission("system:log_view")
    public ApiResponse<Void> clear() {
        logService.clear();
        return ApiResponse.ok();
    }
}

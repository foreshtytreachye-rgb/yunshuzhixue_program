package com.yunshu.zhixue.modules.interview.controller.portal;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewAnswerRequest;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewConfigResponse;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewFinishResponse;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewRecordItem;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewReportResponse;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewStartRequest;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewStartResponse;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewStatsResponse;
import com.yunshu.zhixue.modules.interview.service.InterviewSseProcessor;
import com.yunshu.zhixue.modules.interview.service.PortalInterviewService;
import com.yunshu.zhixue.security.SecurityUtils;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** 学员端 AI 面试（P-I01~P-I08）。 */
@RestController
@RequestMapping("/api/portal/v1/interview")
public class PortalInterviewController {

    private final PortalInterviewService interviewService;
    private final InterviewSseProcessor sseProcessor;

    public PortalInterviewController(PortalInterviewService interviewService,
                                     InterviewSseProcessor sseProcessor) {
        this.interviewService = interviewService;
        this.sseProcessor = sseProcessor;
    }

    @GetMapping("/config")
    public ApiResponse<PortalInterviewConfigResponse> config() {
        return ApiResponse.ok(interviewService.config(SecurityUtils.requireUser().id()));
    }

    @PostMapping("/sessions")
    public ApiResponse<PortalInterviewStartResponse> start(
            @RequestBody PortalInterviewStartRequest request) {
        return ApiResponse.ok(interviewService.start(SecurityUtils.requireUser().id(), request));
    }

    @PostMapping(value = "/sessions/{id}/answers", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter answer(@PathVariable String id,
                             @RequestBody PortalInterviewAnswerRequest request,
                             HttpServletResponse response) {
        Long studentId = SecurityUtils.requireUser().id();
        interviewService.validateTurn(studentId, id, request);
        response.setHeader("Cache-Control", "no-cache");
        response.setHeader("X-Accel-Buffering", "no");
        return sseProcessor.createEmitter(studentId, id, request);
    }

    @PostMapping("/sessions/{id}/finish")
    public ApiResponse<PortalInterviewFinishResponse> finish(@PathVariable String id) {
        return ApiResponse.ok(interviewService.finish(SecurityUtils.requireUser().id(), id));
    }

    @GetMapping("/reports/{id}")
    public ApiResponse<PortalInterviewReportResponse> report(@PathVariable Long id) {
        return ApiResponse.ok(interviewService.report(SecurityUtils.requireUser().id(), id));
    }

    @PostMapping("/reports/{id}/regenerate")
    public ApiResponse<PortalInterviewReportResponse> regenerate(@PathVariable Long id) {
        return ApiResponse.ok(interviewService.regenerate(SecurityUtils.requireUser().id(), id));
    }

    @GetMapping("/records")
    public ApiResponse<PageResult<PortalInterviewRecordItem>> records(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(interviewService.records(SecurityUtils.requireUser().id(), page, pageSize));
    }

    @GetMapping("/records/stats")
    public ApiResponse<PortalInterviewStatsResponse> stats() {
        return ApiResponse.ok(interviewService.stats(SecurityUtils.requireUser().id()));
    }
}

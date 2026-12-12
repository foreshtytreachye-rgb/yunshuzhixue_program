package com.yunshu.zhixue.modules.study.controller.portal;

import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.PortalWrongBookListItem;
import com.yunshu.zhixue.modules.study.dto.PortalWrongBookRedoRequest;
import com.yunshu.zhixue.modules.study.dto.PortalWrongBookStatsResponse;
import com.yunshu.zhixue.modules.study.service.WrongBookService;
import com.yunshu.zhixue.security.SecurityUtils;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 学员端错题本（P-W01~P-W05）。 */
@RestController
@RequestMapping("/api/portal/v1/wrong-questions")
public class PortalWrongBookController {

    private final WrongBookService wrongBookService;

    public PortalWrongBookController(WrongBookService wrongBookService) {
        this.wrongBookService = wrongBookService;
    }

    @GetMapping("/stats")
    public ApiResponse<PortalWrongBookStatsResponse> stats() {
        return ApiResponse.ok(wrongBookService.stats(SecurityUtils.requireUser().id()));
    }

    @GetMapping
    public ApiResponse<PageResult<PortalWrongBookListItem>> list(
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) Integer days,
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(wrongBookService.list(
                SecurityUtils.requireUser().id(), status, type, days, subjectId, sort, page, pageSize));
    }

    @PostMapping("/redo-start")
    public ApiResponse<PortalPracticeStartResponse> redoStart(
            @RequestBody PortalWrongBookRedoRequest request) {
        return ApiResponse.ok(wrongBookService.redoStart(SecurityUtils.requireUser().id(), request));
    }

    @PostMapping("/{id}/mastered")
    public ApiResponse<Void> markMastered(@PathVariable Long id) {
        wrongBookService.markMastered(SecurityUtils.requireUser().id(), id);
        return ApiResponse.ok();
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> remove(@PathVariable Long id) {
        wrongBookService.remove(SecurityUtils.requireUser().id(), id);
        return ApiResponse.ok();
    }
}

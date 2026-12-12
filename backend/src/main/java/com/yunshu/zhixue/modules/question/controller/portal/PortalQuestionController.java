package com.yunshu.zhixue.modules.question.controller.portal;

import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.ApiResponse;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionDetailResponse;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionListItem;
import com.yunshu.zhixue.modules.question.dto.PortalStageResponse;
import com.yunshu.zhixue.modules.question.dto.PortalSubjectResponse;
import com.yunshu.zhixue.modules.question.service.PortalQuestionService;
import com.yunshu.zhixue.security.SecurityUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 学员端题库浏览（P-B01~P-B04）：学科/阶段/题目公开浏览，答案与解析仅登录可见（D4-2）。 */
@RestController
@RequestMapping("/api/portal/v1")
public class PortalQuestionController {

    private final PortalQuestionService portalQuestionService;

    public PortalQuestionController(PortalQuestionService portalQuestionService) {
        this.portalQuestionService = portalQuestionService;
    }

    @GetMapping("/subjects")
    public ApiResponse<List<PortalSubjectResponse>> subjects() {
        return ApiResponse.ok(portalQuestionService.subjects());
    }

    @GetMapping("/subjects/{subjectId}/stages")
    public ApiResponse<List<PortalStageResponse>> stages(@PathVariable Long subjectId) {
        return ApiResponse.ok(portalQuestionService.stages(subjectId));
    }

    @GetMapping("/questions")
    public ApiResponse<PageResult<PortalQuestionListItem>> questions(
            @RequestParam(required = false) Long subjectId,
            @RequestParam(required = false) Long stageId,
            @RequestParam(required = false) Integer type,
            @RequestParam(required = false) Integer difficulty,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize) {
        return ApiResponse.ok(portalQuestionService.questions(
                subjectId, stageId, type, difficulty, keyword, page, pageSize));
    }

    @GetMapping("/questions/{id}")
    public ApiResponse<PortalQuestionDetailResponse> detail(@PathVariable Long id,
                                                            HttpServletRequest request) {
        Long studentId = SecurityUtils.currentUser().map(user -> user.id()).orElse(null);
        // 携带令牌却未通过认证：返回 401 让前端走静默续期，避免把过期登录态当成游客
        if (studentId == null && request.getHeader(HttpHeaders.AUTHORIZATION) != null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return ApiResponse.ok(portalQuestionService.detail(id, studentId));
    }
}

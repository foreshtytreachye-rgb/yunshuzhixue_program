package com.yunshu.zhixue.modules.study.dto;

import com.yunshu.zhixue.modules.question.dto.PortalPracticeQuestion;

import java.util.List;

/** P-P01 响应：practiceId 原样回传，题卡不含答案与解析。 */
public record PortalPracticeStartResponse(
        String practiceId,
        String title,
        List<PortalPracticeQuestion> questions
) {
}

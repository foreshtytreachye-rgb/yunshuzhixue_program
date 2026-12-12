package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/** 简答 AI 批改明细（04 P-P02 aiFeedback）。 */
public record PortalPracticeAiFeedback(
        int score,
        String feedback,
        List<String> keyPoints,
        String reference
) {
}

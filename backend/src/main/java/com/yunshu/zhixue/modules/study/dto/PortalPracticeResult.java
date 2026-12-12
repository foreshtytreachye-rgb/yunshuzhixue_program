package com.yunshu.zhixue.modules.study.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

/** P-P02 单题判分结果。 */
public record PortalPracticeResult(
        Long questionId,
        Integer type,
        @JsonProperty("isCorrect") boolean isCorrect,
        int score,
        String answer,
        String analysis,
        PortalPracticeAiFeedback aiFeedback,
        boolean degraded
) {
}

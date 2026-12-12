package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/** 判分用题目快照（答案 + 正确选项），仅服务端判分使用。 */
public record PortalGradingQuestion(
        Long id,
        Integer type,
        Integer difficulty,
        String content,
        String answer,
        String analysis,
        String tags,
        List<PortalGradingOption> options
) {
}

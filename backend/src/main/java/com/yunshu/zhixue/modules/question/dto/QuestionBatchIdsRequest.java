package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** 批量删除（A-Q11）。 */
public record QuestionBatchIdsRequest(
        @NotNull(message = "请选择题目")
        List<Long> ids
) {
}

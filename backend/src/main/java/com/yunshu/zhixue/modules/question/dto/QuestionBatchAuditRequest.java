package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotNull;

import java.util.List;

/** 批量审核（A-Q16）：ids 与 filter 二选一；filter 用于「一键」按当前筛选跨页处理。 */
public record QuestionBatchAuditRequest(
        List<Long> ids,
        QuestionFilterRequest filter,
        @NotNull(message = "请选择审核结果")
        Boolean pass,
        String rejectReason
) {
}

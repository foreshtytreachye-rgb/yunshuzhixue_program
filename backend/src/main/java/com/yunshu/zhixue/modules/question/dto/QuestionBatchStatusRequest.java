package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/** 批量上架 / 下架（A-Q10）：ids 与 filter 二选一；filter 用于「一键」按当前筛选跨页处理。 */
public record QuestionBatchStatusRequest(
        List<Long> ids,
        QuestionFilterRequest filter,

        @NotBlank(message = "请选择操作")
        @Pattern(regexp = "on|off", message = "操作只能为 on 或 off")
        String action
) {
}

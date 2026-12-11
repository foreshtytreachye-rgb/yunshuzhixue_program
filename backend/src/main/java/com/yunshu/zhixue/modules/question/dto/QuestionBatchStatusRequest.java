package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

import java.util.List;

/** 批量上架 / 下架（A-Q10）。 */
public record QuestionBatchStatusRequest(
        @NotNull(message = "请选择题目")
        List<Long> ids,

        @NotBlank(message = "请选择操作")
        @Pattern(regexp = "on|off", message = "操作只能为 on 或 off")
        String action
) {
}

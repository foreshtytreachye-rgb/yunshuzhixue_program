package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** 上架 / 下架（A-Q08）：on = 上架 / 重新上架，off = 下架。 */
public record QuestionStatusActionRequest(
        @NotBlank(message = "请选择操作")
        @Pattern(regexp = "on|off", message = "操作只能为 on 或 off")
        String action
) {
}

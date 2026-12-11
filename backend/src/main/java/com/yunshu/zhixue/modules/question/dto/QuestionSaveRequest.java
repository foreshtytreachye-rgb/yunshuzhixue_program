package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** 新增 / 编辑题目（A-Q04 / A-Q05，全量覆盖）。 */
public record QuestionSaveRequest(
        @NotNull(message = "请选择阶段")
        Long stageId,

        @NotNull(message = "请选择题型")
        Integer type,

        @NotNull(message = "请选择难度")
        Integer difficulty,

        @NotBlank(message = "请输入题干")
        @Size(max = 10000, message = "题干不能超过 10000 个字符")
        String content,

        List<QuestionOptionInput> options,

        @Size(max = 10000, message = "答案不能超过 10000 个字符")
        String answer,

        @Size(max = 10000, message = "解析不能超过 10000 个字符")
        String analysis,

        @Size(max = 255, message = "标签不能超过 255 个字符")
        String tags
) {
}

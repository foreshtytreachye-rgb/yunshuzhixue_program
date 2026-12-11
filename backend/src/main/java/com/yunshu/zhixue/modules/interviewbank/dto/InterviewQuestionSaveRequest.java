package com.yunshu.zhixue.modules.interviewbank.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 手工录入 / 编辑面试题（A-I03 / A-I04，全量覆盖）。 */
public record InterviewQuestionSaveRequest(
        @NotNull(message = "请选择所属学科")
        Long subjectId,

        @NotBlank(message = "请输入题干")
        @Size(max = 2000, message = "题干不能超过 2000 个字符")
        String content,

        @Size(max = 10000, message = "参考答案不能超过 10000 个字符")
        String referenceAnswer,

        @Size(max = 50, message = "主题不能超过 50 个字符")
        String topic,

        Integer difficulty,

        @Size(max = 255, message = "标签不能超过 255 个字符")
        String tags
) {
}

package com.yunshu.zhixue.modules.question.dto;

import jakarta.validation.constraints.NotBlank;

/** 导入确认（A-Q13）：只携带预览令牌。 */
public record QuestionImportConfirmRequest(
        @NotBlank(message = "预览令牌不能为空")
        String previewToken
) {
}

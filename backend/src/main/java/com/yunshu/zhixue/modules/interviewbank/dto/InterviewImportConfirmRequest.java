package com.yunshu.zhixue.modules.interviewbank.dto;

import jakarta.validation.constraints.NotBlank;

/** 导入确认（A-I08）：只携带预览令牌。 */
public record InterviewImportConfirmRequest(
        @NotBlank(message = "预览令牌不能为空")
        String previewToken
) {
}

package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/** 导入预览（A-Q12）。 */
public record QuestionImportPreviewResponse(
        String fileName,
        long fileSize,
        int totalCount,
        int validCount,
        int warningCount,
        List<QuestionImportWarning> warnings,
        String previewToken
) {
}

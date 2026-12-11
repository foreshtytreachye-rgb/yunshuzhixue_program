package com.yunshu.zhixue.modules.interviewbank.dto;

import java.util.List;

/** Excel 导入预览（A-I07）。 */
public record InterviewImportPreviewResponse(
        String fileName,
        long fileSize,
        int totalCount,
        List<InterviewImportSubjectCount> subjectSummary,
        int warningCount,
        List<InterviewImportWarning> warnings,
        List<InterviewImportRowPreview> rows,
        String previewToken
) {
}

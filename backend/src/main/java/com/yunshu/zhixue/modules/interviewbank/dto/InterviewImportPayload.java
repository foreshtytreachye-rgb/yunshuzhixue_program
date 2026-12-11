package com.yunshu.zhixue.modules.interviewbank.dto;

import java.util.List;

/** Redis 预览载荷（A-I07 / A-I08）。 */
public record InterviewImportPayload(String fileName, List<InterviewImportParsedRow> rows) {
}

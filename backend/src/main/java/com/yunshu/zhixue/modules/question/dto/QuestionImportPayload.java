package com.yunshu.zhixue.modules.question.dto;

import java.util.List;

/** Redis 预览载荷（A-Q12/A-Q13）。 */
public record QuestionImportPayload(String fileName, List<QuestionImportParsedRow> rows) {
}

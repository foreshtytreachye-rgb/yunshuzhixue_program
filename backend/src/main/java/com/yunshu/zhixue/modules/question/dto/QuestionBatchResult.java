package com.yunshu.zhixue.modules.question.dto;

/** 批量状态操作结果：非法流转的行跳过并计数。 */
public record QuestionBatchResult(int updatedCount, int skippedCount) {
}

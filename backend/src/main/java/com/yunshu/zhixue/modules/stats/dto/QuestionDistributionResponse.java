package com.yunshu.zhixue.modules.stats.dto;

import java.util.List;

/** A-D03 题目学科分布（含题目数为 0 的学科）。 */
public record QuestionDistributionResponse(long total, List<QuestionDistributionItem> items) {
}

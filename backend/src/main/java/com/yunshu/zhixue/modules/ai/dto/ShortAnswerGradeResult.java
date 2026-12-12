package com.yunshu.zhixue.modules.ai.dto;

import java.util.List;

/**
 * 简答批改结果（04 P-P02）。
 *
 * @param score     0~10 分
 * @param feedback  评语
 * @param keyPoints 关键要点；降级判分时条目以 ✓/✗ 前缀标记是否命中
 * @param reference 参考答案（来自题目配置）
 * @param degraded  是否为降级判分
 */
public record ShortAnswerGradeResult(
        int score,
        String feedback,
        List<String> keyPoints,
        String reference,
        boolean degraded
) {
}

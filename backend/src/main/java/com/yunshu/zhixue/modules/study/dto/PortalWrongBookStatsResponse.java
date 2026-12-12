package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/** P-W01 错题统计。 */
public record PortalWrongBookStatsResponse(
        long total,
        long toReviewCount,
        long masteredCount,
        int masteryRate,
        List<PortalWrongBookTopItem> top3
) {
}

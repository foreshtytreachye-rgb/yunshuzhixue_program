package com.yunshu.zhixue.modules.interview.dto;

import java.math.BigDecimal;

/** 面试统计聚合行（P-I08）。 */
public class InterviewStatsRow {

    private Long total;
    private BigDecimal avgScore;
    private BigDecimal maxScore;
    private Long totalDuration;

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }

    public BigDecimal getAvgScore() {
        return avgScore;
    }

    public void setAvgScore(BigDecimal avgScore) {
        this.avgScore = avgScore;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public void setMaxScore(BigDecimal maxScore) {
        this.maxScore = maxScore;
    }

    public Long getTotalDuration() {
        return totalDuration;
    }

    public void setTotalDuration(Long totalDuration) {
        this.totalDuration = totalDuration;
    }
}

package com.yunshu.zhixue.modules.study.dto;

/** 错题统计聚合行（P-W01）。 */
public class WrongBookStatRow {

    private Long total;
    private Long pendingCount;
    private Long masteredCount;

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }

    public Long getPendingCount() {
        return pendingCount;
    }

    public void setPendingCount(Long pendingCount) {
        this.pendingCount = pendingCount;
    }

    public Long getMasteredCount() {
        return masteredCount;
    }

    public void setMasteredCount(Long masteredCount) {
        this.masteredCount = masteredCount;
    }
}

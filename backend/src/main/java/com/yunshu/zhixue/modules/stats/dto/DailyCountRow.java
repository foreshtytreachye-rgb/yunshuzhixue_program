package com.yunshu.zhixue.modules.stats.dto;

import java.time.LocalDate;

/** 按自然日聚合的注册数行（A-D02）。 */
public class DailyCountRow {

    private LocalDate day;
    private Long registerCount;

    public LocalDate getDay() {
        return day;
    }

    public void setDay(LocalDate day) {
        this.day = day;
    }

    public Long getRegisterCount() {
        return registerCount;
    }

    public void setRegisterCount(Long registerCount) {
        this.registerCount = registerCount;
    }
}

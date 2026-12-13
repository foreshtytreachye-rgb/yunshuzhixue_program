package com.yunshu.zhixue.modules.stats.dto;

import java.time.LocalDate;

/** 用户增长曲线上的单日注册数（Asia/Shanghai 日界）。 */
public record UserGrowthPoint(LocalDate date, long count) {
}

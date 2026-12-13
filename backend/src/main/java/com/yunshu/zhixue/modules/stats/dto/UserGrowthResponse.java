package com.yunshu.zhixue.modules.stats.dto;

import java.util.List;

/** A-D02 用户增长趋势（日粒度，按 Asia/Shanghai 自然日）。 */
public record UserGrowthResponse(int range, List<UserGrowthPoint> points) {
}

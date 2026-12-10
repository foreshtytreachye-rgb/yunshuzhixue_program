package com.yunshu.zhixue.modules.course.dto;

import java.time.LocalDateTime;
import java.util.List;

/** 课程库列表项（A-C02）。 */
public record CourseResponse(
        Long id,
        String name,
        String coverUrl,
        Integer durationMinutes,
        Integer source,
        String link,
        String bvid,
        Long subjectId,
        List<CourseSubjectItem> subjects,
        LocalDateTime createdAt
) {
}

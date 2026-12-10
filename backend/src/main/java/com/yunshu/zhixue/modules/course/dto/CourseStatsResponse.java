package com.yunshu.zhixue.modules.course.dto;

import java.util.List;

/** 课程库统计卡（A-C01）：附带学科字典，使页面只依赖 course:view。 */
public record CourseStatsResponse(
        long courseCount,
        long totalMinutes,
        long subjectCount,
        List<CourseSubjectOption> subjects
) {
}

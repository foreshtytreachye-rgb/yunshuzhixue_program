package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/** 候选课程分组（A-R11）：「本学科课程」mainSubject=true，其余按主学科归组。 */
public record RouteCandidateGroup(
        Long subjectId,
        String subjectName,
        boolean mainSubject,
        List<RouteCourseCandidate> courses
) {
}

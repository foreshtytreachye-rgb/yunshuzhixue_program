package com.yunshu.zhixue.modules.subject.dto;

/** 学科卡片聚合统计行（A-S02，一次查询避免 N+1）。 */
public class SubjectStatRow {

    private Long subjectId;
    private Long courseCount;
    private Long routeCount;
    private Long questionCount;

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }

    public Long getCourseCount() {
        return courseCount;
    }

    public void setCourseCount(Long courseCount) {
        this.courseCount = courseCount;
    }

    public Long getRouteCount() {
        return routeCount;
    }

    public void setRouteCount(Long routeCount) {
        this.routeCount = routeCount;
    }

    public Long getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(Long questionCount) {
        this.questionCount = questionCount;
    }
}

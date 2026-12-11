package com.yunshu.zhixue.modules.route.dto;

/** 课程-学科关联行（course_subject）。 */
public class RouteSubjectLinkRow {

    private Long courseId;
    private Long subjectId;

    public Long getCourseId() {
        return courseId;
    }

    public void setCourseId(Long courseId) {
        this.courseId = courseId;
    }

    public Long getSubjectId() {
        return subjectId;
    }

    public void setSubjectId(Long subjectId) {
        this.subjectId = subjectId;
    }
}

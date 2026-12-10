package com.yunshu.zhixue.modules.course.dto;

/** 课程关联学科行（含学科名，用于列表展示）。 */
public class CourseSubjectNameRow {

    private Long courseId;
    private Long subjectId;
    private String subjectName;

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

    public String getSubjectName() {
        return subjectName;
    }

    public void setSubjectName(String subjectName) {
        this.subjectName = subjectName;
    }
}

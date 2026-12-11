package com.yunshu.zhixue.modules.student.dto;

/** 学员面试次数聚合行。 */
public class StudentInterviewCountRow {

    private Long studentId;
    private Long interviewCount;

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getInterviewCount() {
        return interviewCount;
    }

    public void setInterviewCount(Long interviewCount) {
        this.interviewCount = interviewCount;
    }
}

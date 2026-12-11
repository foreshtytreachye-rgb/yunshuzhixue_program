package com.yunshu.zhixue.modules.student.dto;

/** 学员刷题统计聚合行（A-U01 / A-U06 / A-U08）。 */
public class StudentPracticeStatRow {

    private Long studentId;
    private Long studyDays;
    private Long practiceCount;
    private Long correctCount;

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
    }

    public Long getStudyDays() {
        return studyDays;
    }

    public void setStudyDays(Long studyDays) {
        this.studyDays = studyDays;
    }

    public Long getPracticeCount() {
        return practiceCount;
    }

    public void setPracticeCount(Long practiceCount) {
        this.practiceCount = practiceCount;
    }

    public Long getCorrectCount() {
        return correctCount;
    }

    public void setCorrectCount(Long correctCount) {
        this.correctCount = correctCount;
    }
}

package com.yunshu.zhixue.modules.stats.dto;

/** A-D01 统计卡聚合行。 */
public class DashboardOverviewRow {

    private Long subjectCount;
    private Long subjectAddedLast30Days;
    private Long questionCount;
    private Long questionAddedThisWeek;
    private Long studentCount;
    private Long studentAddedLast7Days;
    private Long interviewCount;
    private Long interviewLast7Days;
    private Long interviewPrevious7Days;

    public Long getSubjectCount() {
        return subjectCount;
    }

    public void setSubjectCount(Long subjectCount) {
        this.subjectCount = subjectCount;
    }

    public Long getSubjectAddedLast30Days() {
        return subjectAddedLast30Days;
    }

    public void setSubjectAddedLast30Days(Long subjectAddedLast30Days) {
        this.subjectAddedLast30Days = subjectAddedLast30Days;
    }

    public Long getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(Long questionCount) {
        this.questionCount = questionCount;
    }

    public Long getQuestionAddedThisWeek() {
        return questionAddedThisWeek;
    }

    public void setQuestionAddedThisWeek(Long questionAddedThisWeek) {
        this.questionAddedThisWeek = questionAddedThisWeek;
    }

    public Long getStudentCount() {
        return studentCount;
    }

    public void setStudentCount(Long studentCount) {
        this.studentCount = studentCount;
    }

    public Long getStudentAddedLast7Days() {
        return studentAddedLast7Days;
    }

    public void setStudentAddedLast7Days(Long studentAddedLast7Days) {
        this.studentAddedLast7Days = studentAddedLast7Days;
    }

    public Long getInterviewCount() {
        return interviewCount;
    }

    public void setInterviewCount(Long interviewCount) {
        this.interviewCount = interviewCount;
    }

    public Long getInterviewLast7Days() {
        return interviewLast7Days;
    }

    public void setInterviewLast7Days(Long interviewLast7Days) {
        this.interviewLast7Days = interviewLast7Days;
    }

    public Long getInterviewPrevious7Days() {
        return interviewPrevious7Days;
    }

    public void setInterviewPrevious7Days(Long interviewPrevious7Days) {
        this.interviewPrevious7Days = interviewPrevious7Days;
    }
}

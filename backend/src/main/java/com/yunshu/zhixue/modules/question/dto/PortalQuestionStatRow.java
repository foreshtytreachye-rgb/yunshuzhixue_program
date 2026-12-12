package com.yunshu.zhixue.modules.question.dto;

/** 页面内题目答题统计批量聚合行（avoid N+1）。 */
public class PortalQuestionStatRow {

    private Long questionId;
    private Long doneCount;
    private Long correctCount;

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public Long getDoneCount() {
        return doneCount;
    }

    public void setDoneCount(Long doneCount) {
        this.doneCount = doneCount;
    }

    public Long getCorrectCount() {
        return correctCount;
    }

    public void setCorrectCount(Long correctCount) {
        this.correctCount = correctCount;
    }
}

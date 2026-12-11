package com.yunshu.zhixue.modules.question.dto;

/** 答题统计行（practice_record 聚合）。 */
public class QuestionPracticeStatRow {

    private Long doneCount;
    private Long correctCount;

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

package com.yunshu.zhixue.modules.subject.dto;

/** 阶段题目数聚合行（A-S02）。 */
public class StageQuestionRow {

    private Long stageId;
    private Long questionCount;

    public Long getStageId() {
        return stageId;
    }

    public void setStageId(Long stageId) {
        this.stageId = stageId;
    }

    public Long getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(Long questionCount) {
        this.questionCount = questionCount;
    }
}

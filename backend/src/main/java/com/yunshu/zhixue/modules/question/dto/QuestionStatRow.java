package com.yunshu.zhixue.modules.question.dto;

/** 题目统计聚合行。 */
public class QuestionStatRow {

    private Long total;
    private Long published;
    private Long pending;
    private Long single;
    private Long multiple;
    private Long judge;
    private Long shortAnswer;

    public Long getTotal() {
        return total;
    }

    public void setTotal(Long total) {
        this.total = total;
    }

    public Long getPublished() {
        return published;
    }

    public void setPublished(Long published) {
        this.published = published;
    }

    public Long getPending() {
        return pending;
    }

    public void setPending(Long pending) {
        this.pending = pending;
    }

    public Long getSingle() {
        return single;
    }

    public void setSingle(Long single) {
        this.single = single;
    }

    public Long getMultiple() {
        return multiple;
    }

    public void setMultiple(Long multiple) {
        this.multiple = multiple;
    }

    public Long getJudge() {
        return judge;
    }

    public void setJudge(Long judge) {
        this.judge = judge;
    }

    public Long getShortAnswer() {
        return shortAnswer;
    }

    public void setShortAnswer(Long shortAnswer) {
        this.shortAnswer = shortAnswer;
    }
}

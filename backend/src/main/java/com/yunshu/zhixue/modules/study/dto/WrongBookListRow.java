package com.yunshu.zhixue.modules.study.dto;

import java.time.LocalDateTime;

/** 错题列表查询行（P-W02），仅映射 wrong_question 字段。 */
public class WrongBookListRow {

    private Long id;
    private Long questionId;
    private Integer errorCount;
    private Integer correctedCount;
    private Integer status;
    private LocalDateTime lastWrongAt;
    private String lastAnswer;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getQuestionId() {
        return questionId;
    }

    public void setQuestionId(Long questionId) {
        this.questionId = questionId;
    }

    public Integer getErrorCount() {
        return errorCount;
    }

    public void setErrorCount(Integer errorCount) {
        this.errorCount = errorCount;
    }

    public Integer getCorrectedCount() {
        return correctedCount;
    }

    public void setCorrectedCount(Integer correctedCount) {
        this.correctedCount = correctedCount;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getLastWrongAt() {
        return lastWrongAt;
    }

    public void setLastWrongAt(LocalDateTime lastWrongAt) {
        this.lastWrongAt = lastWrongAt;
    }

    public String getLastAnswer() {
        return lastAnswer;
    }

    public void setLastAnswer(String lastAnswer) {
        this.lastAnswer = lastAnswer;
    }
}

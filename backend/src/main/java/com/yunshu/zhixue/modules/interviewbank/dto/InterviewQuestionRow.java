package com.yunshu.zhixue.modules.interviewbank.dto;

import java.time.LocalDateTime;

/** 面试题列表查询行（interview_question JOIN subject）。 */
public class InterviewQuestionRow {

    private Long id;
    private String content;
    private String topic;
    private String tags;
    private Integer difficulty;
    private Integer sourceType;
    private String sourceDocName;
    private Integer sourceSeq;
    private Integer status;
    private LocalDateTime createdAt;
    private Long subjectId;
    private String subjectName;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public String getTopic() {
        return topic;
    }

    public void setTopic(String topic) {
        this.topic = topic;
    }

    public String getTags() {
        return tags;
    }

    public void setTags(String tags) {
        this.tags = tags;
    }

    public Integer getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Integer difficulty) {
        this.difficulty = difficulty;
    }

    public Integer getSourceType() {
        return sourceType;
    }

    public void setSourceType(Integer sourceType) {
        this.sourceType = sourceType;
    }

    public String getSourceDocName() {
        return sourceDocName;
    }

    public void setSourceDocName(String sourceDocName) {
        this.sourceDocName = sourceDocName;
    }

    public Integer getSourceSeq() {
        return sourceSeq;
    }

    public void setSourceSeq(Integer sourceSeq) {
        this.sourceSeq = sourceSeq;
    }

    public Integer getStatus() {
        return status;
    }

    public void setStatus(Integer status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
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

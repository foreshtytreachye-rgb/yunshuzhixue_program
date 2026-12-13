package com.yunshu.zhixue.modules.interview.dto;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Redis 面试会话状态（D4-4 / D4-30）：发起不落库，完整对话与题池暂存。
 * currentTurnType 表示「候选人当前正在回答的环节」：intro / follow_up / main。
 */
public class InterviewSessionState {

    private Long studentId;
    private Long subjectId;
    private String subjectName;
    private Integer difficulty;
    private Integer questionCount;
    private LocalDateTime startedAt;
    private List<InterviewPoolQuestionSnapshot> pool = new ArrayList<>();
    private List<InterviewMainQuestion> askedMain = new ArrayList<>();
    private List<InterviewTranscriptTurn> transcript = new ArrayList<>();
    private Integer answeredMain = 0;
    private String currentTurnType = "intro";
    private Integer currentMainOrder;
    private Integer currentFollowUpForMainOrder;
    private Boolean introFollowUpUsed = false;
    private Boolean currentFollowUpUsed = false;
    private Boolean completed = false;

    public Long getStudentId() {
        return studentId;
    }

    public void setStudentId(Long studentId) {
        this.studentId = studentId;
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

    public Integer getDifficulty() {
        return difficulty;
    }

    public void setDifficulty(Integer difficulty) {
        this.difficulty = difficulty;
    }

    public Integer getQuestionCount() {
        return questionCount;
    }

    public void setQuestionCount(Integer questionCount) {
        this.questionCount = questionCount;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public void setStartedAt(LocalDateTime startedAt) {
        this.startedAt = startedAt;
    }

    public List<InterviewPoolQuestionSnapshot> getPool() {
        return pool;
    }

    public void setPool(List<InterviewPoolQuestionSnapshot> pool) {
        this.pool = pool == null ? new ArrayList<>() : pool;
    }

    public List<InterviewMainQuestion> getAskedMain() {
        return askedMain;
    }

    public void setAskedMain(List<InterviewMainQuestion> askedMain) {
        this.askedMain = askedMain == null ? new ArrayList<>() : askedMain;
    }

    public List<InterviewTranscriptTurn> getTranscript() {
        return transcript;
    }

    public void setTranscript(List<InterviewTranscriptTurn> transcript) {
        this.transcript = transcript == null ? new ArrayList<>() : transcript;
    }

    public Integer getAnsweredMain() {
        return answeredMain;
    }

    public void setAnsweredMain(Integer answeredMain) {
        this.answeredMain = answeredMain == null ? 0 : answeredMain;
    }

    public String getCurrentTurnType() {
        return currentTurnType;
    }

    public void setCurrentTurnType(String currentTurnType) {
        this.currentTurnType = currentTurnType;
    }

    public Integer getCurrentMainOrder() {
        return currentMainOrder;
    }

    public void setCurrentMainOrder(Integer currentMainOrder) {
        this.currentMainOrder = currentMainOrder;
    }

    public Integer getCurrentFollowUpForMainOrder() {
        return currentFollowUpForMainOrder;
    }

    public void setCurrentFollowUpForMainOrder(Integer currentFollowUpForMainOrder) {
        this.currentFollowUpForMainOrder = currentFollowUpForMainOrder;
    }

    public Boolean getIntroFollowUpUsed() {
        return introFollowUpUsed;
    }

    public void setIntroFollowUpUsed(Boolean introFollowUpUsed) {
        this.introFollowUpUsed = introFollowUpUsed == null ? false : introFollowUpUsed;
    }

    public Boolean getCurrentFollowUpUsed() {
        return currentFollowUpUsed;
    }

    public void setCurrentFollowUpUsed(Boolean currentFollowUpUsed) {
        this.currentFollowUpUsed = currentFollowUpUsed == null ? false : currentFollowUpUsed;
    }

    public Boolean getCompleted() {
        return completed;
    }

    public void setCompleted(Boolean completed) {
        this.completed = completed == null ? false : completed;
    }
}

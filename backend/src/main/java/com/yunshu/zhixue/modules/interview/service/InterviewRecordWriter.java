package com.yunshu.zhixue.modules.interview.service;

import com.yunshu.zhixue.modules.interview.entity.InterviewQuestionScore;
import com.yunshu.zhixue.modules.interview.entity.InterviewRecord;
import com.yunshu.zhixue.modules.interview.entity.InterviewReport;
import com.yunshu.zhixue.modules.interview.mapper.InterviewQuestionScoreMapper;
import com.yunshu.zhixue.modules.interview.mapper.InterviewRecordMapper;
import com.yunshu.zhixue.modules.interview.mapper.InterviewReportMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/** 面试结束落库：interview_record + interview_question_score + interview_report 单事务（P-I04）。 */
@Component
public class InterviewRecordWriter {

    private final InterviewRecordMapper recordMapper;
    private final InterviewQuestionScoreMapper scoreMapper;
    private final InterviewReportMapper reportMapper;

    public InterviewRecordWriter(InterviewRecordMapper recordMapper,
                                 InterviewQuestionScoreMapper scoreMapper,
                                 InterviewReportMapper reportMapper) {
        this.recordMapper = recordMapper;
        this.scoreMapper = scoreMapper;
        this.reportMapper = reportMapper;
    }

    @Transactional
    public Long save(InterviewRecord record,
                     List<InterviewQuestionScore> scores,
                     String transcriptJson,
                     String radarJson,
                     String strengths,
                     String weaknesses,
                     String suggestions,
                     String improvementCardsJson) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        record.setTranscriptJson(transcriptJson);
        record.setCreatedAt(now);
        record.setUpdatedAt(now);
        recordMapper.insert(record);
        for (InterviewQuestionScore score : scores) {
            score.setInterviewRecordId(record.getId());
            score.setCreatedAt(now);
            score.setUpdatedAt(now);
            scoreMapper.insert(score);
        }
        InterviewReport report = new InterviewReport();
        report.setInterviewRecordId(record.getId());
        report.setRadarJson(radarJson);
        report.setStrengths(strengths);
        report.setWeaknesses(weaknesses);
        report.setSuggestions(suggestions);
        report.setImprovementCardsJson(improvementCardsJson);
        report.setCreatedAt(now);
        report.setUpdatedAt(now);
        reportMapper.insert(report);
        return report.getId();
    }
}

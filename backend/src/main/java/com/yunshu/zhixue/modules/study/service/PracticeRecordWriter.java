package com.yunshu.zhixue.modules.study.service;

import com.yunshu.zhixue.modules.study.entity.PracticeRecord;
import com.yunshu.zhixue.modules.study.entity.WrongQuestion;
import com.yunshu.zhixue.modules.study.mapper.PracticeRecordMapper;
import com.yunshu.zhixue.modules.study.mapper.WrongQuestionMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 刷题结果落库（04 P-P02 ③~⑤）：作答明细 + 错题 upsert 在同一事务内完成。
 * 事务边界独立于 AI 调用，避免外部模型耗时占用数据库连接。
 */
@Component
public class PracticeRecordWriter {

    private static final int WRONG_PENDING = 1;

    private final PracticeRecordMapper practiceRecordMapper;
    private final WrongQuestionMapper wrongQuestionMapper;

    public PracticeRecordWriter(PracticeRecordMapper practiceRecordMapper,
                                WrongQuestionMapper wrongQuestionMapper) {
        this.practiceRecordMapper = practiceRecordMapper;
        this.wrongQuestionMapper = wrongQuestionMapper;
    }

    @Transactional
    public void persist(Long studentId, int mode, List<GradedAnswer> gradedAnswers) {
        if (gradedAnswers.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        List<Long> questionIds = gradedAnswers.stream()
                .map(GradedAnswer::questionId)
                .distinct()
                .toList();
        Map<Long, WrongQuestion> existing = new LinkedHashMap<>();
        for (WrongQuestion wrong : wrongQuestionMapper.selectAnyByQuestionIds(studentId, questionIds)) {
            existing.putIfAbsent(wrong.getQuestionId(), wrong);
        }

        for (GradedAnswer graded : gradedAnswers) {
            PracticeRecord record = new PracticeRecord();
            record.setStudentId(studentId);
            record.setQuestionId(graded.questionId());
            record.setMode(mode);
            record.setIsCorrect(graded.correct() ? 1 : 0);
            record.setDurationSeconds(graded.durationSeconds());
            record.setPracticedAt(now);
            record.setCreatedAt(now);
            record.setUpdatedAt(now);
            practiceRecordMapper.insert(record);

            WrongQuestion wrong = existing.get(graded.questionId());
            if (graded.correct()) {
                if (wrong != null && Objects.equals(wrong.getDeleteFlag(), 0)) {
                    wrongQuestionMapper.creditCorrect(wrong.getId(), now);
                }
                continue;
            }

            if (wrong == null) {
                insertWrong(studentId, graded, now);
            } else {
                wrongQuestionMapper.updateOnWrong(wrong.getId(), now, graded.rawAnswer());
            }
        }
    }

    private void insertWrong(Long studentId, GradedAnswer graded, LocalDateTime now) {
        WrongQuestion wrong = new WrongQuestion();
        wrong.setStudentId(studentId);
        wrong.setQuestionId(graded.questionId());
        wrong.setErrorCount(1);
        wrong.setCorrectedCount(0);
        wrong.setStatus(WRONG_PENDING);
        wrong.setLastWrongAt(now);
        wrong.setLastAnswer(graded.rawAnswer());
        wrong.setCreatedAt(now);
        wrong.setUpdatedAt(now);
        try {
            wrongQuestionMapper.insert(wrong);
        } catch (DuplicateKeyException ex) {
            // 并发首次答错：唯一键兜底后转为更新，避免整次提交失败
            WrongQuestion concurrent = wrongQuestionMapper.selectAny(studentId, graded.questionId());
            if (concurrent != null) {
                wrongQuestionMapper.updateOnWrong(concurrent.getId(), now, graded.rawAnswer());
            }
        }
    }
}

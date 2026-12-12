package com.yunshu.zhixue.modules.question.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.question.dto.PortalGradingOption;
import com.yunshu.zhixue.modules.question.dto.PortalGradingQuestion;
import com.yunshu.zhixue.modules.question.dto.PortalGradingQuestionRow;
import com.yunshu.zhixue.modules.question.dto.PortalPracticeQuestion;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionDetailResponse;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionListItem;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionOption;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionRow;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionStatRow;
import com.yunshu.zhixue.modules.question.dto.PortalStageResponse;
import com.yunshu.zhixue.modules.question.dto.PortalSubjectResponse;
import com.yunshu.zhixue.modules.question.dto.PortalSubjectRow;
import com.yunshu.zhixue.modules.question.dto.PortalWrongBookQuestionRow;
import com.yunshu.zhixue.modules.question.dto.PortalWrongBookQuestionView;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** 学员端题库浏览与刷题题目查询（P-B01~P-B04、P-P01 组卷、P-P02 判分取数）。 */
@Service
public class PortalQuestionService {

    private static final int TYPE_SINGLE = 1;
    private static final int TYPE_MULTIPLE = 2;
    private static final int MAX_PRACTICE_COUNT = 50;
    private static final int MAX_KEYWORD_LENGTH = 100;

    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final SubjectMapper subjectMapper;

    public PortalQuestionService(QuestionMapper questionMapper,
                                 QuestionOptionMapper questionOptionMapper,
                                 SubjectMapper subjectMapper) {
        this.questionMapper = questionMapper;
        this.questionOptionMapper = questionOptionMapper;
        this.subjectMapper = subjectMapper;
    }

    /* ---------------- P-B01 学科列表 ---------------- */

    public List<PortalSubjectResponse> subjects() {
        return questionMapper.selectPortalSubjects().stream()
                .map(this::toSubjectResponse)
                .toList();
    }

    private PortalSubjectResponse toSubjectResponse(PortalSubjectRow row) {
        return new PortalSubjectResponse(row.getId(), row.getName(), row.getDescription(),
                row.getIcon(), row.getThemeColor(), longValue(row.getStageCount()), row.getSortOrder());
    }

    /* ---------------- P-B02 阶段列表 ---------------- */

    public List<PortalStageResponse> stages(Long subjectId) {
        if (subjectId == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "学科 id 不能为空");
        }
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学科不存在或已删除");
        }
        return questionMapper.selectPortalStages(subjectId).stream()
                .map(row -> new PortalStageResponse(row.getId(), row.getName(), row.getIcon(),
                        longValue(row.getQuestionCount()), row.getSortOrder()))
                .toList();
    }

    /* ---------------- P-B03 题目列表 ---------------- */

    public PageResult<PortalQuestionListItem> questions(Long subjectId, Long stageId, Integer type,
                                                       Integer difficulty, String keyword,
                                                       int page, int pageSize) {
        validateType(type);
        validateDifficulty(difficulty);
        validateId(subjectId, "subjectId");
        validateId(stageId, "stageId");
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        String safeKeyword = normalizeKeyword(keyword);
        IPage<PortalQuestionRow> result = questionMapper.selectPortalQuestionPage(
                new Page<>(safePage, safeSize), subjectId, stageId, type, difficulty, safeKeyword);

        List<Long> questionIds = result.getRecords().stream().map(PortalQuestionRow::getId).toList();
        Map<Long, PortalQuestionStatRow> stats = practiceStats(questionIds);
        List<PortalQuestionListItem> list = result.getRecords().stream()
                .map(row -> {
                    PortalQuestionStatRow stat = stats.get(row.getId());
                    long done = stat == null ? 0 : longValue(stat.getDoneCount());
                    long correct = stat == null ? 0 : longValue(stat.getCorrectCount());
                    int accuracy = done == 0 ? 0 : (int) Math.round(correct * 100.0 / done);
                    return new PortalQuestionListItem(row.getId(), row.getType(), row.getDifficulty(),
                            row.getContent(), row.getSubjectName(), row.getStageName(), row.getTags(),
                            done, accuracy);
                })
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    private Map<Long, PortalQuestionStatRow> practiceStats(List<Long> questionIds) {
        if (questionIds.isEmpty()) {
            return Map.of();
        }
        return questionMapper.selectPortalPracticeStats(questionIds).stream()
                .collect(Collectors.toMap(PortalQuestionStatRow::getQuestionId, row -> row));
    }

    /* ---------------- P-B04 题目详情 ---------------- */

    public PortalQuestionDetailResponse detail(Long questionId, Long studentId) {
        PortalQuestionRow row = questionMapper.selectPortalQuestionById(questionId);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "题目不存在或已下架");
        }
        List<QuestionOption> options = questionOptionMapper.selectActiveByQuestionId(questionId);
        boolean loggedIn = studentId != null;
        String answer = loggedIn ? resolveAnswer(row.getType(), row.getAnswer(), options) : null;
        boolean inWrongBook = loggedIn
                && questionMapper.countPortalWrongQuestion(studentId, questionId) > 0;
        return new PortalQuestionDetailResponse(
                row.getId(), row.getType(), row.getDifficulty(), row.getContent(),
                row.getSubjectId(), row.getSubjectName(), row.getStageId(), row.getStageName(),
                row.getTags(),
                options.stream().map(option -> new PortalQuestionOption(
                        option.getOptionKey(), option.getOptionText())).toList(),
                answer,
                loggedIn ? row.getAnalysis() : null,
                inWrongBook);
    }

    /* ---------------- P-P01 组卷 ---------------- */

    public List<PortalPracticeQuestion> drawQuestions(Long subjectId, Long stageId, Integer type,
                                                      Integer difficulty, int count, boolean random) {
        validateType(type);
        validateDifficulty(difficulty);
        validateId(subjectId, "subjectId");
        validateId(stageId, "stageId");
        int limit = Math.max(1, Math.min(count, MAX_PRACTICE_COUNT));
        List<PortalQuestionRow> rows = questionMapper.selectPortalPracticePool(
                subjectId, stageId, type, difficulty, random, limit);
        return toPracticeQuestions(rows);
    }

    public PortalPracticeQuestion practiceQuestion(Long questionId) {
        PortalQuestionRow row = questionMapper.selectPortalQuestionById(questionId);
        if (row == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "题目不存在或已下架");
        }
        return toPracticeQuestions(List.of(row)).get(0);
    }

    /** 按 id 取已上架题卡；顺序由调用方决定（返回顺序不保证与入参一致）。 */
    public List<PortalPracticeQuestion> practiceQuestionsByIds(List<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            return List.of();
        }
        return toPracticeQuestions(questionMapper.selectPortalQuestionsByIds(questionIds));
    }

    private List<PortalPracticeQuestion> toPracticeQuestions(List<PortalQuestionRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, List<QuestionOption>> options = optionsByQuestion(
                rows.stream().map(PortalQuestionRow::getId).toList());
        List<PortalPracticeQuestion> questions = new ArrayList<>(rows.size());
        for (PortalQuestionRow row : rows) {
            questions.add(new PortalPracticeQuestion(
                    row.getId(), row.getType(), row.getDifficulty(), row.getContent(),
                    optionViews(options.getOrDefault(row.getId(), List.of())),
                    row.getSubjectName(), row.getStageName(), row.getTags()));
        }
        return questions;
    }

    /* ---------------- P-W02 错题本题目视图 ---------------- */

    /**
     * 错题本历史资产：包含已下架/逻辑删除题目，不按 status / delete_flag 过滤（03 A7）。
     */
    public List<PortalWrongBookQuestionView> wrongBookQuestions(List<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            return List.of();
        }
        List<PortalWrongBookQuestionRow> rows = questionMapper.selectPortalWrongBookQuestions(questionIds);
        Map<Long, List<QuestionOption>> options = optionsByQuestion(
                rows.stream().map(PortalWrongBookQuestionRow::getId).toList());
        return rows.stream()
                .map(row -> new PortalWrongBookQuestionView(
                        row.getId(), row.getType(), row.getDifficulty(), row.getContent(),
                        row.getSubjectId(), row.getSubjectName(), row.getStageId(), row.getStageName(),
                        optionViews(options.getOrDefault(row.getId(), List.of())),
                        resolveAnswer(row.getType(), row.getAnswer(),
                                options.getOrDefault(row.getId(), List.of())),
                        trimToNull(row.getAnalysis())))
                .toList();
    }

    /* ---------------- P-P02 判分取数 ---------------- */

    public List<PortalGradingQuestion> gradingQuestions(List<Long> questionIds) {
        if (questionIds == null || questionIds.isEmpty()) {
            return List.of();
        }
        List<PortalGradingQuestionRow> rows = questionMapper.selectPortalGradingQuestions(questionIds);
        Map<Long, List<QuestionOption>> options = optionsByQuestion(
                rows.stream().map(PortalGradingQuestionRow::getId).toList());
        return rows.stream()
                .map(row -> new PortalGradingQuestion(
                        row.getId(), row.getType(), row.getDifficulty(), row.getContent(),
                        trimToNull(row.getAnswer()), trimToNull(row.getAnalysis()), row.getTags(),
                        options.getOrDefault(row.getId(), List.of()).stream()
                                .map(option -> new PortalGradingOption(option.getOptionKey(),
                                        option.getOptionText(),
                                        Objects.equals(option.getIsCorrect(), 1)))
                                .toList()))
                .toList();
    }

    /* ---------------- 公共工具 ---------------- */

    private Map<Long, List<QuestionOption>> optionsByQuestion(List<Long> questionIds) {
        if (questionIds.isEmpty()) {
            return Map.of();
        }
        return questionOptionMapper.selectActiveByQuestionIds(questionIds).stream()
                .collect(Collectors.groupingBy(QuestionOption::getQuestionId,
                        LinkedHashMap::new, Collectors.toList()));
    }

    private List<PortalQuestionOption> optionViews(List<QuestionOption> options) {
        return options.stream()
                .map(option -> new PortalQuestionOption(option.getOptionKey(), option.getOptionText()))
                .toList();
    }

    /** 正确答案展示值：单选=标识、多选=逗号分隔标识、判断/简答=原文。 */
    public String resolveAnswer(Integer type, String questionAnswer, List<QuestionOption> options) {
        if (Objects.equals(type, TYPE_SINGLE) || Objects.equals(type, TYPE_MULTIPLE)) {
            List<String> keys = options.stream()
                    .filter(option -> Objects.equals(option.getIsCorrect(), 1))
                    .map(QuestionOption::getOptionKey)
                    .sorted()
                    .toList();
            return keys.isEmpty() ? null : String.join(",", keys);
        }
        return trimToNull(questionAnswer);
    }

    private void validateType(Integer type) {
        if (type != null && (type < 1 || type > 4)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "题型不合法");
        }
    }

    private void validateDifficulty(Integer difficulty) {
        if (difficulty != null && (difficulty < 1 || difficulty > 3)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "难度不合法");
        }
    }

    private void validateId(Long id, String name) {
        if (id != null && id <= 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, name + " 不合法");
        }
    }

    private String normalizeKeyword(String keyword) {
        String value = trimToNull(keyword);
        if (value != null && value.length() > MAX_KEYWORD_LENGTH) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "关键词不能超过 100 个字符");
        }
        return value;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private long longValue(Long value) {
        return value == null ? 0 : value;
    }
}

package com.yunshu.zhixue.modules.interviewbank.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionDetailResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionRow;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionRowResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionSaveRequest;
import com.yunshu.zhixue.modules.interviewbank.entity.InterviewQuestion;
import com.yunshu.zhixue.modules.interviewbank.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;

/** 面试题库管理（A-I01 ~ A-I05）。 */
@Service
public class InterviewQuestionService {

    private static final int DEFAULT_DIFFICULTY = 2;
    private static final int SOURCE_MANUAL = 2;
    private static final int STATUS_PUBLISHED = 1;

    private final InterviewQuestionMapper interviewQuestionMapper;
    private final SubjectMapper subjectMapper;

    public InterviewQuestionService(InterviewQuestionMapper interviewQuestionMapper,
                                    SubjectMapper subjectMapper) {
        this.interviewQuestionMapper = interviewQuestionMapper;
        this.subjectMapper = subjectMapper;
    }

    /* ---------------- A-I01 列表 ---------------- */

    public PageResult<InterviewQuestionRowResponse> list(String keyword, Long subjectId, String topic,
                                                         Boolean unclassified, Integer difficulty,
                                                         int page, int pageSize) {
        String normalizedTopic = trimToNull(topic);
        boolean onlyUnclassified = Boolean.TRUE.equals(unclassified);
        if (onlyUnclassified && normalizedTopic != null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "主题筛选与「只看未分类」不能同时使用");
        }
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        IPage<InterviewQuestionRow> result = interviewQuestionMapper.selectPageWithSubject(
                new Page<>(safePage, safeSize), trimToNull(keyword), subjectId,
                normalizedTopic, onlyUnclassified, difficulty);
        List<InterviewQuestionRowResponse> list = result.getRecords().stream()
                .map(this::toRowResponse)
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    private InterviewQuestionRowResponse toRowResponse(InterviewQuestionRow row) {
        return new InterviewQuestionRowResponse(row.getId(), row.getContent(), row.getSubjectId(),
                row.getSubjectName(), row.getDifficulty(), row.getTopic(), row.getTags(),
                row.getSourceType(), row.getSourceDocName(), row.getSourceSeq(), row.getStatus(),
                row.getCreatedAt());
    }

    /* ---------------- A-I02 详情 ---------------- */

    public InterviewQuestionDetailResponse detail(Long id) {
        InterviewQuestion question = requireQuestion(id);
        Subject subject = subjectMapper.selectById(question.getSubjectId());
        return new InterviewQuestionDetailResponse(
                question.getId(),
                question.getSubjectId(),
                subject == null ? null : subject.getName(),
                question.getContent(),
                question.getReferenceAnswer(),
                question.getTopic(),
                question.getDifficulty(),
                question.getTags(),
                question.getSourceType(),
                question.getSourceDocName(),
                question.getSourceSeq(),
                question.getStatus(),
                question.getCreatedAt(),
                question.getUpdatedAt());
    }

    /* ---------------- A-I03 手工录入 ---------------- */

    @Transactional
    public Long create(InterviewQuestionSaveRequest request) {
        requireSubject(request.subjectId());
        String content = normalizeContent(request.content());
        String referenceAnswer = normalizeReferenceAnswer(request.referenceAnswer());
        String topic = normalizeTopic(request.topic());
        int difficulty = normalizeDifficulty(request.difficulty());
        String tags = normalizeTags(request.tags());

        LocalDateTime now = nowUtc();
        InterviewQuestion question = new InterviewQuestion();
        question.setSubjectId(request.subjectId());
        question.setContent(content);
        question.setReferenceAnswer(referenceAnswer);
        question.setTopic(topic);
        question.setDifficulty(difficulty);
        question.setTags(tags);
        question.setSourceType(SOURCE_MANUAL);
        question.setStatus(STATUS_PUBLISHED);
        question.setCreatedAt(now);
        question.setUpdatedAt(now);
        interviewQuestionMapper.insert(question);
        return question.getId();
    }

    /* ---------------- A-I04 编辑（全量覆盖） ---------------- */

    @Transactional
    public void update(Long id, InterviewQuestionSaveRequest request) {
        requireQuestion(id);
        requireSubject(request.subjectId());
        String content = normalizeContent(request.content());
        String referenceAnswer = normalizeReferenceAnswer(request.referenceAnswer());
        String topic = normalizeTopic(request.topic());
        int difficulty = normalizeDifficulty(request.difficulty());
        String tags = normalizeTags(request.tags());

        // 来源三字段（source_type / source_doc_name / source_seq）不因编辑而变化
        interviewQuestionMapper.update(null, Wrappers.<InterviewQuestion>lambdaUpdate()
                .eq(InterviewQuestion::getId, id)
                .set(InterviewQuestion::getSubjectId, request.subjectId())
                .set(InterviewQuestion::getContent, content)
                .set(InterviewQuestion::getReferenceAnswer, referenceAnswer)
                .set(InterviewQuestion::getTopic, topic)
                .set(InterviewQuestion::getDifficulty, difficulty)
                .set(InterviewQuestion::getTags, tags)
                .set(InterviewQuestion::getUpdatedAt, nowUtc()));
    }

    /* ---------------- A-I05 删除 ---------------- */

    @Transactional
    public void delete(Long id) {
        requireQuestion(id);
        interviewQuestionMapper.deleteById(id);
    }

    /* ---------------- 通用校验 ---------------- */

    private InterviewQuestion requireQuestion(Long id) {
        InterviewQuestion question = id == null ? null : interviewQuestionMapper.selectById(id);
        if (question == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "面试题不存在");
        }
        return question;
    }

    private void requireSubject(Long subjectId) {
        Subject subject = subjectId == null ? null : subjectMapper.selectById(subjectId);
        if (subject == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "所属学科不存在或已删除");
        }
    }

    private String normalizeContent(String raw) {
        String value = trimToNull(raw);
        if (value == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请输入题干");
        }
        if (value.length() > 2000) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "题干不能超过 2000 个字符");
        }
        return value;
    }

    private String normalizeReferenceAnswer(String raw) {
        String value = trimToNull(raw);
        if (value != null && value.length() > 10000) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "参考答案不能超过 10000 个字符");
        }
        return value;
    }

    private String normalizeTopic(String raw) {
        String value = trimToNull(raw);
        if (value != null && value.length() > 50) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "主题不能超过 50 个字符");
        }
        return value;
    }

    private int normalizeDifficulty(Integer difficulty) {
        int value = difficulty == null ? DEFAULT_DIFFICULTY : difficulty;
        if (value < 1 || value > 3) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "难度只能为 1 简单 / 2 中等 / 3 困难");
        }
        return value;
    }

    private String normalizeTags(String raw) {
        String value = trimToNull(raw);
        if (value == null) {
            return null;
        }
        List<String> parts = Arrays.stream(value.split("[,，、;；]"))
                .map(String::trim)
                .filter(part -> !part.isEmpty())
                .distinct()
                .toList();
        if (parts.isEmpty()) {
            return null;
        }
        String joined = String.join(",", parts);
        if (joined.length() > 255) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "标签拼接后不能超过 255 个字符");
        }
        return joined;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}

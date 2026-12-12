package com.yunshu.zhixue.modules.question.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.question.dto.QuestionAuditRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchAuditRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchIdsRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchResult;
import com.yunshu.zhixue.modules.question.dto.QuestionBatchStatusRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionFilterRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionDetailResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionOptionInput;
import com.yunshu.zhixue.modules.question.dto.QuestionOptionResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionPracticeStatRow;
import com.yunshu.zhixue.modules.question.dto.QuestionRow;
import com.yunshu.zhixue.modules.question.dto.QuestionRowResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionSaveRequest;
import com.yunshu.zhixue.modules.question.dto.QuestionStageDictRow;
import com.yunshu.zhixue.modules.question.dto.QuestionStageGroup;
import com.yunshu.zhixue.modules.question.dto.QuestionStageOption;
import com.yunshu.zhixue.modules.question.dto.QuestionStatRow;
import com.yunshu.zhixue.modules.question.dto.QuestionStatsResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionStatusActionRequest;
import com.yunshu.zhixue.modules.question.entity.Question;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.StageMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 题库管理（A-Q01~A-Q11、A-Q16）。 */
@Service
public class QuestionService {

    private static final int TYPE_SINGLE = 1;
    private static final int TYPE_MULTIPLE = 2;
    private static final int TYPE_JUDGE = 3;
    private static final int TYPE_SHORT = 4;

    private static final int STATUS_PUBLISHED = 1;
    private static final int STATUS_OFFLINE = 2;
    private static final int STATUS_PENDING = 3;
    private static final int STATUS_REJECTED = 5;

    private static final int MAX_BATCH = 100;
    private static final int MAX_SCOPE = 1000;
    private static final String[] OPTION_KEYS = {"A", "B", "C", "D", "E", "F"};

    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final StageMapper stageMapper;
    private final SubjectMapper subjectMapper;

    public QuestionService(QuestionMapper questionMapper,
                           QuestionOptionMapper questionOptionMapper,
                           StageMapper stageMapper,
                           SubjectMapper subjectMapper) {
        this.questionMapper = questionMapper;
        this.questionOptionMapper = questionOptionMapper;
        this.stageMapper = stageMapper;
        this.subjectMapper = subjectMapper;
    }

    /* ---------------- A-Q01 统计卡 + 阶段字典 ---------------- */

    public QuestionStatsResponse stats() {
        QuestionStatRow row = questionMapper.selectStats();
        return new QuestionStatsResponse(
                longValue(row.getTotal()),
                longValue(row.getPublished()),
                longValue(row.getPending()),
                longValue(row.getSingle()),
                longValue(row.getMultiple()),
                longValue(row.getJudge()),
                longValue(row.getShortAnswer()),
                stageGroups());
    }

    private List<QuestionStageGroup> stageGroups() {
        Map<Long, String> subjectNames = new LinkedHashMap<>();
        Map<Long, List<QuestionStageOption>> grouped = new LinkedHashMap<>();
        for (QuestionStageDictRow row : questionMapper.selectStageDict()) {
            subjectNames.putIfAbsent(row.getSubjectId(), row.getSubjectName());
            grouped.computeIfAbsent(row.getSubjectId(), key -> new ArrayList<>())
                    .add(new QuestionStageOption(row.getStageId(), row.getStageName()));
        }
        return subjectNames.entrySet().stream()
                .map(entry -> new QuestionStageGroup(entry.getKey(), entry.getValue(),
                        grouped.getOrDefault(entry.getKey(), List.of())))
                .toList();
    }

    /* ---------------- A-Q02 列表 ---------------- */

    public PageResult<QuestionRowResponse> list(String keyword, Long subjectId, Long stageId,
                                                Integer type, Integer difficulty, Integer status,
                                                int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        IPage<QuestionRow> result = questionMapper.selectPageWithStage(
                new Page<>(safePage, safeSize), trimToNull(keyword), subjectId, stageId,
                type, difficulty, status);
        List<QuestionRowResponse> list = result.getRecords().stream()
                .map(this::toRowResponse)
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    private QuestionRowResponse toRowResponse(QuestionRow row) {
        return new QuestionRowResponse(row.getId(), row.getContent(), row.getTags(), row.getType(),
                row.getDifficulty(), row.getStatus(), row.getStageId(), row.getStageName(),
                row.getSubjectId(), row.getSubjectName(), row.getCreatedAt());
    }

    /* ---------------- A-Q03 详情 ---------------- */

    public QuestionDetailResponse detail(Long id) {
        Question question = requireQuestion(id);
        Stage stage = stageMapper.selectById(question.getStageId());
        Subject subject = stage == null ? null : subjectMapper.selectById(stage.getSubjectId());
        List<QuestionOptionResponse> options = questionOptionMapper.selectActiveByQuestionId(id)
                .stream()
                .map(option -> new QuestionOptionResponse(option.getOptionKey(), option.getOptionText(),
                        Objects.equals(option.getIsCorrect(), 1), option.getSortOrder()))
                .toList();
        QuestionPracticeStatRow practice = questionMapper.selectPracticeStat(id);
        long done = longValue(practice.getDoneCount());
        long correct = longValue(practice.getCorrectCount());
        int accuracy = done == 0 ? 0 : (int) Math.round(correct * 100.0 / done);
        return new QuestionDetailResponse(
                question.getId(),
                question.getStageId(),
                stage == null ? "阶段#" + question.getStageId() : stage.getName(),
                stage == null ? null : stage.getSubjectId(),
                subject == null ? null : subject.getName(),
                question.getType(),
                question.getDifficulty(),
                question.getStatus(),
                question.getContent(),
                options,
                question.getAnswer(),
                question.getAnalysis(),
                question.getTags(),
                question.getRejectReason(),
                done,
                correct,
                accuracy,
                question.getCreatedAt());
    }

    /* ---------------- A-Q04 新增 ---------------- */

    @Transactional
    public Long create(QuestionSaveRequest request) {
        requireStage(request.stageId());
        validateTypeAndDifficulty(request.type(), request.difficulty());
        List<OptionSpec> options = buildOptions(request.type(), request.options());
        String answer = resolveAnswer(request.type(), request.answer());

        LocalDateTime now = nowUtc();
        Question question = new Question();
        question.setStageId(request.stageId());
        question.setType(request.type());
        question.setDifficulty(request.difficulty());
        question.setContent(request.content().trim());
        question.setAnswer(answer);
        question.setAnalysis(trimToNull(request.analysis()));
        question.setTags(normalizeTags(request.tags()));
        question.setStatus(STATUS_PENDING);
        question.setCreatedAt(now);
        question.setUpdatedAt(now);
        questionMapper.insert(question);
        replaceOptions(question.getId(), options);
        return question.getId();
    }

    /* ---------------- A-Q05 编辑（全量覆盖） ---------------- */

    @Transactional
    public void update(Long id, QuestionSaveRequest request) {
        Question question = requireQuestion(id);
        requireStage(request.stageId());
        validateTypeAndDifficulty(request.type(), request.difficulty());
        List<OptionSpec> options = buildOptions(request.type(), request.options());
        String answer = resolveAnswer(request.type(), request.answer());

        int status = question.getStatus();
        String rejectReason = question.getRejectReason();
        if (Objects.equals(status, STATUS_REJECTED)) {
            status = STATUS_PENDING;
        }
        if (Objects.equals(status, STATUS_PUBLISHED) || Objects.equals(status, STATUS_OFFLINE)
                || Objects.equals(status, STATUS_PENDING)) {
            rejectReason = null;
        }

        questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, id)
                .set(Question::getStageId, request.stageId())
                .set(Question::getType, request.type())
                .set(Question::getDifficulty, request.difficulty())
                .set(Question::getContent, request.content().trim())
                .set(Question::getAnswer, answer)
                .set(Question::getAnalysis, trimToNull(request.analysis()))
                .set(Question::getTags, normalizeTags(request.tags()))
                .set(Question::getStatus, status)
                .set(Question::getRejectReason, rejectReason)
                .set(Question::getUpdatedAt, nowUtc()));
        replaceOptions(id, options);
    }

    /* ---------------- A-Q06 删除 ---------------- */

    @Transactional
    public void delete(Long id) {
        requireQuestion(id);
        questionMapper.deleteById(id);
    }

    /* ---------------- A-Q07 审核 ---------------- */

    @Transactional
    public void audit(Long id, QuestionAuditRequest request) {
        Question question = requireQuestion(id);
        if (!Objects.equals(question.getStatus(), STATUS_PENDING)) {
            throw new BusinessException(ErrorCode.INVALID_STATE_TRANSITION, "仅待审核题目可审核");
        }
        LocalDateTime now = nowUtc();
        if (Boolean.TRUE.equals(request.pass())) {
            questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                    .eq(Question::getId, id)
                    .set(Question::getStatus, STATUS_PUBLISHED)
                    .set(Question::getRejectReason, null)
                    .set(Question::getUpdatedAt, now));
            return;
        }
        String reason = trimToNull(request.rejectReason());
        if (reason == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "审核不通过时必须填写驳回原因");
        }
        if (reason.length() > 255) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "驳回原因不能超过 255 个字符");
        }
        questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, id)
                .set(Question::getStatus, STATUS_REJECTED)
                .set(Question::getRejectReason, reason)
                .set(Question::getUpdatedAt, now));
    }

    /* ---------------- A-Q08 上架 / 下架 ---------------- */

    @Transactional
    public void updateStatus(Long id, QuestionStatusActionRequest request) {
        Question question = requireQuestion(id);
        if (!applyStatus(question, request.action())) {
            throw new BusinessException(ErrorCode.INVALID_STATE_TRANSITION, "当前状态不允许该操作");
        }
    }

    private boolean applyStatus(Question question, String action) {
        int current = question.getStatus();
        LocalDateTime now = nowUtc();
        if ("off".equals(action)) {
            if (current != STATUS_PUBLISHED) {
                return false;
            }
            questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                    .eq(Question::getId, question.getId())
                    .set(Question::getStatus, STATUS_OFFLINE)
                    .set(Question::getUpdatedAt, now));
            return true;
        }
        if (current != STATUS_OFFLINE) {
            return false;
        }
        // 「上架」= 重新进入审核队列
        questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, question.getId())
                .set(Question::getStatus, STATUS_PENDING)
                .set(Question::getRejectReason, null)
                .set(Question::getUpdatedAt, now));
        return true;
    }

    /* ---------------- A-Q09 重新提交 ---------------- */

    @Transactional
    public void resubmit(Long id) {
        Question question = requireQuestion(id);
        if (!Objects.equals(question.getStatus(), STATUS_REJECTED)) {
            throw new BusinessException(ErrorCode.INVALID_STATE_TRANSITION, "仅已驳回题目可重新提交");
        }
        questionMapper.update(null, Wrappers.<Question>lambdaUpdate()
                .eq(Question::getId, id)
                .set(Question::getStatus, STATUS_PENDING)
                .set(Question::getRejectReason, null)
                .set(Question::getUpdatedAt, nowUtc()));
    }

    /* ---------------- A-Q10 批量上架 / 下架 ---------------- */

    @Transactional
    public QuestionBatchResult batchStatus(QuestionBatchStatusRequest request) {
        if (request.ids() != null && !request.ids().isEmpty()) {
            List<Long> ids = normalizeIds(request.ids());
            List<Question> questions = questionMapper.selectBatchIds(ids);
            if (questions.size() != ids.size()) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "部分题目不存在或已被删除");
            }
            int updated = 0;
            int skipped = 0;
            for (Question question : questions) {
                if (applyStatus(question, request.action())) {
                    updated++;
                } else {
                    skipped++;
                }
            }
            return new QuestionBatchResult(updated, skipped);
        }

        int requiredStatus = "off".equals(request.action()) ? STATUS_PUBLISHED : STATUS_OFFLINE;
        int targetStatus = "off".equals(request.action()) ? STATUS_OFFLINE : STATUS_PENDING;
        List<Question> questions = resolveFilterScope(request.filter(), requiredStatus);
        if (questions.isEmpty()) {
            return new QuestionBatchResult(0, 0);
        }
        List<Long> ids = questions.stream().map(Question::getId).toList();
        LambdaUpdateWrapper<Question> update = Wrappers.<Question>lambdaUpdate()
                .in(Question::getId, ids)
                .set(Question::getStatus, targetStatus)
                .set(Question::getUpdatedAt, nowUtc());
        if ("on".equals(request.action())) {
            update.set(Question::getRejectReason, null);
        }
        questionMapper.update(null, update);
        return new QuestionBatchResult(ids.size(), 0);
    }

    /* ---------------- A-Q16 批量审核 ---------------- */

    @Transactional
    public QuestionBatchResult batchAudit(QuestionBatchAuditRequest request) {
        List<Question> questions;
        if (request.ids() != null && !request.ids().isEmpty()) {
            List<Long> ids = normalizeIds(request.ids());
            questions = questionMapper.selectBatchIds(ids);
            if (questions.size() != ids.size()) {
                throw new BusinessException(ErrorCode.NOT_FOUND, "部分题目不存在或已被删除");
            }
        } else {
            questions = resolveFilterScope(request.filter(), STATUS_PENDING);
        }

        List<Long> pendingIds = questions.stream()
                .filter(question -> Objects.equals(question.getStatus(), STATUS_PENDING))
                .map(Question::getId)
                .toList();
        int skipped = questions.size() - pendingIds.size();
        if (pendingIds.isEmpty()) {
            return new QuestionBatchResult(0, skipped);
        }

        LambdaUpdateWrapper<Question> update = Wrappers.<Question>lambdaUpdate()
                .in(Question::getId, pendingIds)
                .set(Question::getUpdatedAt, nowUtc());
        if (Boolean.TRUE.equals(request.pass())) {
            update.set(Question::getStatus, STATUS_PUBLISHED)
                    .set(Question::getRejectReason, null);
        } else {
            String reason = trimToNull(request.rejectReason());
            if (reason == null) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "审核不通过时必须填写驳回原因");
            }
            if (reason.length() > 255) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "驳回原因不能超过 255 个字符");
            }
            update.set(Question::getStatus, STATUS_REJECTED)
                    .set(Question::getRejectReason, reason);
        }
        questionMapper.update(null, update);
        return new QuestionBatchResult(pendingIds.size(), skipped);
    }

    /** 按筛选范围取题目；状态由具体操作强制，避免与前端状态筛选冲突。 */
    private List<Question> resolveFilterScope(QuestionFilterRequest filter, int requiredStatus) {
        if (filter == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择题目或筛选范围");
        }
        String keyword = validateFilter(filter);
        long count = questionMapper.countByScope(keyword, filter.subjectId(), filter.stageId(),
                filter.type(), filter.difficulty(), requiredStatus);
        if (count == 0) {
            return List.of();
        }
        if (count > MAX_SCOPE) {
            throw new BusinessException(ErrorCode.PARAM_INVALID,
                    "单次最多处理 " + MAX_SCOPE + " 道题目，请缩小筛选范围");
        }
        List<Long> ids = questionMapper.selectIdsByScope(keyword, filter.subjectId(), filter.stageId(),
                filter.type(), filter.difficulty(), requiredStatus, MAX_SCOPE);
        return ids.isEmpty() ? List.of() : questionMapper.selectBatchIds(ids);
    }

    private String validateFilter(QuestionFilterRequest filter) {
        String keyword = trimToNull(filter.keyword());
        if (keyword != null && keyword.length() > 100) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "关键词不能超过 100 个字符");
        }
        if (filter.subjectId() != null && filter.subjectId() <= 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "学科 ID 不合法");
        }
        if (filter.stageId() != null && filter.stageId() <= 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "阶段 ID 不合法");
        }
        if (filter.type() != null && (filter.type() < TYPE_SINGLE || filter.type() > TYPE_SHORT)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "题型不合法");
        }
        if (filter.difficulty() != null && (filter.difficulty() < 1 || filter.difficulty() > 3)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "难度不合法");
        }
        return keyword;
    }

    /* ---------------- A-Q11 批量删除 ---------------- */

    @Transactional
    public void batchDelete(QuestionBatchIdsRequest request) {
        List<Long> ids = normalizeIds(request.ids());
        questionMapper.delete(Wrappers.<Question>lambdaQuery().in(Question::getId, ids));
    }

    /* ---------------- 选项 / 答案 / 标签 ---------------- */

    private List<OptionSpec> buildOptions(int type, List<QuestionOptionInput> inputs) {
        if (type != TYPE_SINGLE && type != TYPE_MULTIPLE) {
            return List.of();
        }
        if (inputs == null || inputs.size() < 2) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "单选 / 多选题至少需要 2 个选项");
        }
        if (inputs.size() > 6) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "选项最多 6 项");
        }
        List<OptionSpec> specs = new ArrayList<>();
        int correctCount = 0;
        for (int index = 0; index < inputs.size(); index++) {
            QuestionOptionInput input = inputs.get(index);
            String text = input == null || input.text() == null ? "" : input.text().trim();
            if (text.isEmpty()) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "选项内容不能为空");
            }
            if (text.length() > 500) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "选项内容不能超过 500 个字符");
            }
            boolean correct = Boolean.TRUE.equals(input != null ? input.correct() : null);
            if (correct) {
                correctCount++;
            }
            specs.add(new OptionSpec(OPTION_KEYS[index], text, correct, index + 1));
        }
        if (correctCount == 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请至少设置 1 个正确选项");
        }
        if (type == TYPE_SINGLE && correctCount != 1) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "单选题必须且只能有 1 个正确选项");
        }
        return specs;
    }

    /** answer 只对判断 / 简答有意义；单选 / 多选一律 null。 */
    private String resolveAnswer(int type, String answer) {
        if (type == TYPE_JUDGE) {
            String normalized = normalizeJudgeAnswer(answer);
            if (normalized == null) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "判断题答案只能为「正确」或「错误」");
            }
            return normalized;
        }
        if (type == TYPE_SHORT) {
            return trimToNull(answer);
        }
        return null;
    }

    private String normalizeJudgeAnswer(String answer) {
        String value = trimToNull(answer);
        if (value == null) {
            return null;
        }
        return switch (value) {
            case "正确", "对", "是", "√", "T", "t", "true", "TRUE" -> "正确";
            case "错误", "错", "否", "×", "F", "f", "false", "FALSE" -> "错误";
            default -> null;
        };
    }

    private String normalizeTags(String tags) {
        String value = trimToNull(tags);
        if (value == null) {
            return null;
        }
        List<String> parts = java.util.Arrays.stream(value.split("[,，、;；]"))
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

    private void replaceOptions(Long questionId, List<OptionSpec> specs) {
        List<QuestionOption> existing = questionOptionMapper.selectAllByQuestionIncludingDeleted(questionId);
        Map<String, QuestionOption> byKey = existing.stream()
                .collect(Collectors.toMap(QuestionOption::getOptionKey, Function.identity(), (a, b) -> a));
        Set<String> desired = new HashSet<>();
        LocalDateTime now = nowUtc();
        for (OptionSpec spec : specs) {
            desired.add(spec.key());
            QuestionOption row = byKey.get(spec.key());
            if (row == null) {
                QuestionOption option = new QuestionOption();
                option.setQuestionId(questionId);
                option.setOptionKey(spec.key());
                option.setOptionText(spec.text());
                option.setIsCorrect(spec.correct() ? 1 : 0);
                option.setSortOrder(spec.sortOrder());
                option.setCreatedAt(now);
                option.setUpdatedAt(now);
                questionOptionMapper.insert(option);
            } else {
                questionOptionMapper.restore(row.getId(), spec.text(), spec.correct() ? 1 : 0,
                        spec.sortOrder(), now);
            }
        }
        for (QuestionOption row : existing) {
            if (Objects.equals(row.getDeleteFlag(), 0) && !desired.contains(row.getOptionKey())) {
                questionOptionMapper.markDeleted(row.getId(), now);
            }
        }
    }

    /* ---------------- 通用 ---------------- */

    private void validateTypeAndDifficulty(Integer type, Integer difficulty) {
        if (type == null || type < TYPE_SINGLE || type > TYPE_SHORT) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "题型不合法");
        }
        if (difficulty == null || difficulty < 1 || difficulty > 3) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "难度不合法");
        }
    }

    private Stage requireStage(Long stageId) {
        Stage stage = stageId == null ? null : stageMapper.selectById(stageId);
        if (stage == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "阶段不存在或已删除");
        }
        return stage;
    }

    private Question requireQuestion(Long id) {
        Question question = id == null ? null : questionMapper.selectById(id);
        if (question == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "题目不存在");
        }
        return question;
    }

    private List<Long> normalizeIds(List<Long> raw) {
        if (raw == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择题目");
        }
        List<Long> ids = raw.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择题目");
        }
        if (ids.stream().anyMatch(id -> id <= 0)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "题目 ID 不合法");
        }
        if (ids.size() > MAX_BATCH) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "单次最多操作 " + MAX_BATCH + " 道题目");
        }
        return ids;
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

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private record OptionSpec(String key, String text, boolean correct, int sortOrder) {
    }
}

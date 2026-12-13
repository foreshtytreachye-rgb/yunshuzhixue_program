package com.yunshu.zhixue.modules.interview.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.ai.dto.GeneratedInterviewQuestion;
import com.yunshu.zhixue.modules.ai.dto.InterviewAnswerItem;
import com.yunshu.zhixue.modules.ai.dto.InterviewDimension;
import com.yunshu.zhixue.modules.ai.dto.InterviewGradeInput;
import com.yunshu.zhixue.modules.ai.dto.InterviewPoolQuestion;
import com.yunshu.zhixue.modules.ai.dto.InterviewQuestionGrade;
import com.yunshu.zhixue.modules.ai.dto.InterviewReportData;
import com.yunshu.zhixue.modules.ai.dto.InterviewReportInput;
import com.yunshu.zhixue.modules.ai.dto.InterviewTurnDecision;
import com.yunshu.zhixue.modules.ai.service.InterviewAiService;
import com.yunshu.zhixue.modules.interview.dto.InterviewMainQuestion;
import com.yunshu.zhixue.modules.interview.dto.InterviewPoolQuestionSnapshot;
import com.yunshu.zhixue.modules.interview.dto.InterviewRecordRow;
import com.yunshu.zhixue.modules.interview.dto.InterviewSessionState;
import com.yunshu.zhixue.modules.interview.dto.InterviewStatsRow;
import com.yunshu.zhixue.modules.interview.dto.InterviewTranscriptTurn;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewAnswerRequest;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewConfigResponse;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewFinishResponse;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewQuestionReview;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewRecordItem;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewReportResponse;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewStartRequest;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewStartResponse;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewStatsResponse;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewSubject;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewTurnQuestion;
import com.yunshu.zhixue.modules.interview.dto.PortalInterviewTurnResponse;
import com.yunshu.zhixue.modules.interview.entity.InterviewQuestionScore;
import com.yunshu.zhixue.modules.interview.entity.InterviewRecord;
import com.yunshu.zhixue.modules.interview.entity.InterviewReport;
import com.yunshu.zhixue.modules.interview.mapper.InterviewQuestionScoreMapper;
import com.yunshu.zhixue.modules.interview.mapper.InterviewRecordMapper;
import com.yunshu.zhixue.modules.interview.mapper.InterviewReportMapper;
import com.yunshu.zhixue.modules.interviewbank.entity.InterviewQuestion;
import com.yunshu.zhixue.modules.interviewbank.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * AI 面试（P-I01~P-I08，D4-30）：
 * 开场自我介绍/项目介绍 → AI 从题池自适应选题 + 最多 1 次追问 → 结束后批量评分并生成报告。
 */
@Service
public class PortalInterviewService {

    private static final List<Integer> QUESTION_COUNTS = List.of(3, 5, 8, 10, 15);
    private static final int DEFAULT_COUNT = 10;
    private static final int DEFAULT_DIFFICULTY = 2;
    private static final int TIMEOUT_MINUTES = 5;
    private static final int MAX_DIRECTION_SORT = 8;
    private static final int MAX_DURATION_SECONDS = 3600;
    private static final int POOL_MULTIPLIER = 2;
    private static final int MAX_POOL = 30;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");

    private final SubjectMapper subjectMapper;
    private final InterviewQuestionMapper interviewQuestionMapper;
    private final InterviewAiService interviewAiService;
    private final InterviewQuotaService quotaService;
    private final InterviewSessionStore sessionStore;
    private final InterviewRecordMapper recordMapper;
    private final InterviewQuestionScoreMapper scoreMapper;
    private final InterviewReportMapper reportMapper;
    private final InterviewRecordWriter recordWriter;
    private final ObjectMapper objectMapper;

    public PortalInterviewService(SubjectMapper subjectMapper,
                                  InterviewQuestionMapper interviewQuestionMapper,
                                  InterviewAiService interviewAiService,
                                  InterviewQuotaService quotaService,
                                  InterviewSessionStore sessionStore,
                                  InterviewRecordMapper recordMapper,
                                  InterviewQuestionScoreMapper scoreMapper,
                                  InterviewReportMapper reportMapper,
                                  InterviewRecordWriter recordWriter,
                                  ObjectMapper objectMapper) {
        this.subjectMapper = subjectMapper;
        this.interviewQuestionMapper = interviewQuestionMapper;
        this.interviewAiService = interviewAiService;
        this.quotaService = quotaService;
        this.sessionStore = sessionStore;
        this.recordMapper = recordMapper;
        this.scoreMapper = scoreMapper;
        this.reportMapper = reportMapper;
        this.recordWriter = recordWriter;
        this.objectMapper = objectMapper;
    }

    /* ---------------- P-I01 配置 ---------------- */

    public PortalInterviewConfigResponse config(Long studentId) {
        List<PortalInterviewSubject> subjects = subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                        .le(Subject::getSortOrder, MAX_DIRECTION_SORT)
                        .orderByAsc(Subject::getSortOrder)
                        .orderByAsc(Subject::getId)).stream()
                .map(subject -> new PortalInterviewSubject(subject.getId(), subject.getName()))
                .toList();
        return new PortalInterviewConfigResponse(
                subjects, List.of(1, 2, 3), QUESTION_COUNTS, DEFAULT_COUNT,
                quotaService.remaining(studentId), TIMEOUT_MINUTES);
    }

    /* ---------------- P-I02 发起面试 ---------------- */

    public PortalInterviewStartResponse start(Long studentId, PortalInterviewStartRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请求参数不能为空");
        }
        Subject subject = requireDirectionSubject(request.subjectId());
        int difficulty = request.difficulty() == null ? DEFAULT_DIFFICULTY : request.difficulty();
        if (difficulty < 1 || difficulty > 3) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "面试难度不合法");
        }
        int count = request.count() == null ? DEFAULT_COUNT : request.count();
        if (!QUESTION_COUNTS.contains(count)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "面试题目数量不合法");
        }
        if (quotaService.remaining(studentId) <= 0) {
            throw new BusinessException(ErrorCode.INTERVIEW_QUOTA_EXHAUSTED);
        }

        int poolTarget = Math.min(count * POOL_MULTIPLIER, MAX_POOL);
        List<InterviewQuestion> bank = interviewQuestionMapper.selectRandomPublished(
                subject.getId(), difficulty, poolTarget);
        List<InterviewPoolQuestionSnapshot> pool = new ArrayList<>();
        for (InterviewQuestion question : bank) {
            pool.add(new InterviewPoolQuestionSnapshot(question.getId(), question.getContent(),
                    question.getReferenceAnswer(), "bank", question.getTopic(), question.getTags()));
        }
        if (pool.size() < poolTarget) {
            List<String> existing = pool.stream()
                    .map(InterviewPoolQuestionSnapshot::content)
                    .toList();
            List<GeneratedInterviewQuestion> generated = interviewAiService.generateQuestions(
                    subject.getName(), difficulty, poolTarget - pool.size(), existing);
            for (GeneratedInterviewQuestion question : generated) {
                pool.add(new InterviewPoolQuestionSnapshot(null, question.content(),
                        question.referenceAnswer(), "ai", question.topic(), question.tags()));
            }
        }
        if (pool.size() < count) {
            throw new BusinessException(ErrorCode.QUESTION_POOL_INSUFFICIENT,
                    "该方向与难度暂无可用的面试题，请稍后再试或选择其他方向");
        }
        Collections.shuffle(pool);

        quotaService.consume(studentId);
        String sessionId = UUID.randomUUID().toString();
        String opening = "你好，我是本次的 AI 面试官。本次面试方向是「" + subject.getName()
                + "」，难度为「" + difficultyLabel(difficulty) + "」，预计 " + count
                + " 道主问题。请先做一个简短的自我介绍，并介绍最近做过的一个项目。";
        InterviewSessionState state = new InterviewSessionState();
        state.setStudentId(studentId);
        state.setSubjectId(subject.getId());
        state.setSubjectName(subject.getName());
        state.setDifficulty(difficulty);
        state.setQuestionCount(count);
        state.setStartedAt(LocalDateTime.now(ZoneOffset.UTC));
        state.setPool(pool);
        state.setAskedMain(new ArrayList<>());
        state.setTranscript(new ArrayList<>());
        state.getTranscript().add(new InterviewTranscriptTurn(
                "ai", "intro", opening, null, null, null, null, nowTime()));
        state.setAnsweredMain(0);
        state.setCurrentTurnType("intro");
        state.setIntroFollowUpUsed(false);
        state.setCurrentFollowUpUsed(false);
        state.setCompleted(false);
        sessionStore.save(sessionId, state);
        return new PortalInterviewStartResponse(sessionId, opening, count);
    }

    private Subject requireDirectionSubject(Long subjectId) {
        if (subjectId == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择面试方向");
        }
        Subject subject = subjectMapper.selectById(subjectId);
        if (subject == null || subject.getSortOrder() == null
                || subject.getSortOrder() > MAX_DIRECTION_SORT) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "面试方向不存在");
        }
        return subject;
    }

    /* ---------------- P-I03 一轮对话 ---------------- */

    public void validateTurn(Long studentId, String sessionId, PortalInterviewAnswerRequest request) {
        InterviewSessionState state = requireSession(studentId, sessionId);
        if (Boolean.TRUE.equals(state.getCompleted())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "面试已结束，请查看报告");
        }
        if (request == null || trimToNull(request.studentAnswer()) == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "作答内容不能为空");
        }
        validateDuration(request.durationSeconds());
    }

    public PortalInterviewTurnResponse turn(Long studentId, String sessionId,
                                            PortalInterviewAnswerRequest request) {
        InterviewSessionState state = requireSession(studentId, sessionId);
        if (Boolean.TRUE.equals(state.getCompleted())) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "面试已结束，请查看报告");
        }
        if (request == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "作答内容不能为空");
        }
        String answer = trimToNull(request.studentAnswer());
        if (answer == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "作答内容不能为空");
        }
        validateDuration(request.durationSeconds());

        String turnType = state.getCurrentTurnType() == null ? "intro" : state.getCurrentTurnType();
        boolean introStage = "intro".equals(turnType)
                || ("follow_up".equals(turnType) && state.getCurrentFollowUpForMainOrder() == null);
        boolean followUpUsed = "follow_up".equals(turnType);
        Integer mainOrder = "main".equals(turnType)
                ? state.getCurrentMainOrder() : state.getCurrentFollowUpForMainOrder();
        state.getTranscript().add(new InterviewTranscriptTurn(
                "user", turnType, answer, mainOrder, null, null,
                request.durationSeconds(), nowTime()));
        if ("main".equals(turnType)) {
            state.setAnsweredMain(state.getAnsweredMain() + 1);
        }

        List<InterviewPoolQuestion> pool = new ArrayList<>();
        for (int i = 0; i < state.getPool().size(); i++) {
            InterviewPoolQuestionSnapshot item = state.getPool().get(i);
            pool.add(new InterviewPoolQuestion(i, item.content(), item.topic(), item.tags()));
        }
        String transcriptText = formatTranscript(state.getTranscript());
        InterviewTurnDecision decision = interviewAiService.decideTurn(
                state.getSubjectName(), state.getDifficulty(), state.getQuestionCount(),
                state.getAskedMain().size(), transcriptText, pool, introStage, followUpUsed);
        String action = decision.action();
        boolean degraded = decision.degraded();

        if (InterviewTurnDecision.ACTION_FOLLOW_UP.equals(action)
                && (followUpUsed || trimToNull(decision.followUpQuestion()) == null)) {
            action = InterviewTurnDecision.ACTION_NEXT_QUESTION;
        }
        if (InterviewTurnDecision.ACTION_NEXT_QUESTION.equals(action)
                && (state.getAskedMain().size() >= state.getQuestionCount() || state.getPool().isEmpty())) {
            action = InterviewTurnDecision.ACTION_FINISH;
        }
        boolean overriddenFinish = false;
        if (InterviewTurnDecision.ACTION_FINISH.equals(action)
                && state.getAskedMain().size() < state.getQuestionCount() && !state.getPool().isEmpty()) {
            action = InterviewTurnDecision.ACTION_NEXT_QUESTION;
            overriddenFinish = true;
        }

        if (InterviewTurnDecision.ACTION_FOLLOW_UP.equals(action)) {
            String reply = replyOr(decision.reply(), "好的，我们继续聊一下这个点。");
            appendAiReply(state, reply);
            String followUp = trimToNull(decision.followUpQuestion());
            Integer followUpMainOrder = introStage ? null : state.getCurrentMainOrder();
            state.getTranscript().add(new InterviewTranscriptTurn(
                    "ai", "follow_up", followUp, followUpMainOrder, null, "ai", null, nowTime()));
            state.setCurrentTurnType("follow_up");
            state.setCurrentFollowUpForMainOrder(followUpMainOrder);
            if (introStage) {
                state.setIntroFollowUpUsed(true);
                state.setCurrentMainOrder(null);
            } else {
                state.setCurrentFollowUpUsed(true);
            }
            sessionStore.save(sessionId, state);
            return new PortalInterviewTurnResponse("follow_up", reply,
                    new PortalInterviewTurnQuestion("follow_up", null, null, followUp, "ai"),
                    state.getAnsweredMain(), state.getQuestionCount(), false, degraded);
        }

        if (InterviewTurnDecision.ACTION_NEXT_QUESTION.equals(action)) {
            int index = decision.questionIndex() == null ? 0 : decision.questionIndex();
            if (index < 0 || index >= state.getPool().size()) {
                index = 0;
            }
            InterviewPoolQuestionSnapshot selected = state.getPool().remove(index);
            int order = state.getAskedMain().size() + 1;
            state.getAskedMain().add(new InterviewMainQuestion(order, selected.questionId(),
                    selected.content(), selected.referenceAnswer(), selected.source()));
            String reply = overriddenFinish
                    ? "好的，我们继续下一题。"
                    : replyOr(decision.reply(), "好的，我们继续下一题。");
            appendAiReply(state, reply);
            state.getTranscript().add(new InterviewTranscriptTurn(
                    "ai", "main", selected.content(), order, selected.questionId(),
                    selected.source(), null, nowTime()));
            state.setCurrentTurnType("main");
            state.setCurrentMainOrder(order);
            state.setCurrentFollowUpForMainOrder(null);
            state.setCurrentFollowUpUsed(false);
            sessionStore.save(sessionId, state);
            return new PortalInterviewTurnResponse("main", reply,
                    new PortalInterviewTurnQuestion("main", order, selected.questionId(),
                            selected.content(), selected.source()),
                    state.getAnsweredMain(), state.getQuestionCount(), false, degraded);
        }

        String closing = InterviewTurnDecision.ACTION_FINISH.equals(decision.action())
                ? replyOr(decision.reply(), defaultClosing())
                : defaultClosing();
        state.getTranscript().add(new InterviewTranscriptTurn(
                "ai", "closing", closing, null, null, null, null, nowTime()));
        state.setCurrentTurnType("closing");
        state.setCompleted(true);
        sessionStore.save(sessionId, state);
        return new PortalInterviewTurnResponse("closing", closing, null,
                state.getAnsweredMain(), state.getQuestionCount(), true, degraded);
    }

    private void appendAiReply(InterviewSessionState state, String reply) {
        String value = trimToNull(reply);
        if (value != null) {
            state.getTranscript().add(new InterviewTranscriptTurn(
                    "ai", "reply", value, null, null, null, null, nowTime()));
        }
    }

    private String replyOr(String value, String fallback) {
        String normalized = trimToNull(value);
        return normalized == null ? fallback : normalized;
    }

    private String defaultClosing() {
        return "好的，今天的面试就到这里。感谢你的参与，我正在为你整理面试报告。";
    }

    private void validateDuration(Integer durationSeconds) {
        if (durationSeconds != null && (durationSeconds < 0 || durationSeconds > MAX_DURATION_SECONDS)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "作答时长不合法");
        }
    }

    private InterviewSessionState requireSession(Long studentId, String sessionId) {
        InterviewSessionState state = sessionStore.get(sessionId);
        if (state == null || !Objects.equals(state.getStudentId(), studentId)
                || state.getTranscript() == null || state.getTranscript().isEmpty()
                || state.getPool() == null || state.getAskedMain() == null
                || state.getQuestionCount() == null) {
            throw new BusinessException(ErrorCode.INTERVIEW_SESSION_NOT_FOUND);
        }
        return state;
    }

    /* ---------------- P-I04 结束面试（批量评分） ---------------- */

    public PortalInterviewFinishResponse finish(Long studentId, String sessionId) {
        InterviewSessionState state = requireSession(studentId, sessionId);
        String transcriptText = formatTranscript(state.getTranscript());

        Map<Integer, String> mainAnswers = new HashMap<>();
        int totalDuration = 0;
        for (InterviewTranscriptTurn turn : state.getTranscript()) {
            if ("user".equals(turn.role()) && turn.durationSeconds() != null) {
                totalDuration += Math.max(0, Math.min(turn.durationSeconds(), MAX_DURATION_SECONDS));
            }
            if ("user".equals(turn.role()) && "main".equals(turn.type())
                    && turn.mainOrder() != null) {
                mainAnswers.put(turn.mainOrder(), turn.content());
            }
        }

        List<InterviewGradeInput> gradeInputs = new ArrayList<>();
        for (InterviewMainQuestion main : state.getAskedMain()) {
            gradeInputs.add(new InterviewGradeInput(main.order(), main.content(),
                    main.referenceAnswer(), mainAnswers.get(main.order())));
        }
        List<InterviewQuestionGrade> grades = interviewAiService.gradeBatch(
                state.getSubjectName(), state.getDifficulty(), transcriptText, gradeInputs);
        Map<Integer, InterviewQuestionGrade> gradeByOrder = new LinkedHashMap<>();
        for (InterviewQuestionGrade grade : grades) {
            gradeByOrder.put(grade.order(), grade);
        }

        double totalScore = 0;
        boolean anyDegraded = grades.stream().anyMatch(InterviewQuestionGrade::degraded);
        List<InterviewQuestionScore> scoreRows = new ArrayList<>();
        List<InterviewAnswerItem> reportAnswers = new ArrayList<>();
        for (InterviewMainQuestion main : state.getAskedMain()) {
            InterviewQuestionGrade grade = gradeByOrder.get(main.order());
            double score = grade == null ? 0 : grade.score();
            String feedback = grade == null ? "本题未完成评分。" : grade.feedback();
            if (grade == null) {
                anyDegraded = true;
            }
            String answer = mainAnswers.get(main.order());
            totalScore += score;
            reportAnswers.add(new InterviewAnswerItem(main.order(), main.content(),
                    main.referenceAnswer(), answer, score, feedback));

            InterviewQuestionScore row = new InterviewQuestionScore();
            row.setQuestionOrder(main.order());
            row.setQuestionId(main.questionId());
            row.setQuestionText(main.content());
            row.setStudentAnswer(answer);
            row.setScore(BigDecimal.valueOf(score).setScale(1, RoundingMode.HALF_UP));
            row.setAiFeedback(feedback);
            scoreRows.add(row);
        }
        int askedMain = state.getAskedMain().size();
        double overall = askedMain == 0 ? 0 : round1(totalScore / askedMain);
        InterviewReportData report = interviewAiService.generateReport(new InterviewReportInput(
                state.getSubjectName(), state.getDifficulty(), overall, reportAnswers, transcriptText));
        boolean degraded = report.degraded() || anyDegraded;

        InterviewRecord record = new InterviewRecord();
        record.setStudentId(studentId);
        record.setSubjectId(state.getSubjectId());
        record.setDifficulty(state.getDifficulty());
        record.setQuestionCount(state.getQuestionCount());
        record.setOverallScore(BigDecimal.valueOf(overall).setScale(1, RoundingMode.HALF_UP));
        record.setTotalDuration(totalDuration);
        record.setStartedAt(state.getStartedAt() == null
                ? LocalDateTime.now(ZoneOffset.UTC) : state.getStartedAt());
        record.setCompletedAt(LocalDateTime.now(ZoneOffset.UTC));

        String radarJson = serialize(Map.of(
                "dimensions", report.dimensions(),
                "degraded", degraded));
        String transcriptJson = serialize(state.getTranscript());
        Long reportId = recordWriter.save(record, scoreRows, transcriptJson, radarJson,
                serialize(report.strengths()), serialize(report.weaknesses()),
                serialize(report.suggestions()), serialize(report.improveCards()));
        sessionStore.delete(sessionId);
        return new PortalInterviewFinishResponse(reportId, overall);
    }

    /* ---------------- P-I05 报告详情 ---------------- */

    public PortalInterviewReportResponse report(Long studentId, Long reportId) {
        InterviewReport report = reportMapper.selectById(reportId);
        if (report == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报告不存在");
        }
        InterviewRecord record = recordMapper.selectById(report.getInterviewRecordId());
        if (record == null || !Objects.equals(record.getStudentId(), studentId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报告不存在");
        }
        return buildReportResponse(studentId, record, report);
    }

    private PortalInterviewReportResponse buildReportResponse(Long studentId, InterviewRecord record,
                                                               InterviewReport report) {
        Subject subject = subjectMapper.selectById(record.getSubjectId());
        List<InterviewQuestionScore> scores = scoreMapper.selectByRecordId(record.getId());
        double overall = record.getOverallScore() == null ? 0 : record.getOverallScore().doubleValue();
        RadarData radar = parseRadar(report.getRadarJson(), overall);
        BigDecimal previous = recordMapper.selectPreviousOverall(
                studentId, record.getSubjectId(), record.getCompletedAt(), record.getId());
        Double trendDelta = previous == null ? null : round1(overall - previous.doubleValue());
        int aiCount = (int) scores.stream().filter(score -> score.getQuestionId() == null).count();
        int askedMain = scores.size();
        int aiCoverage = askedMain == 0 ? 0 : (int) Math.round(aiCount * 100.0 / askedMain);

        List<PortalInterviewQuestionReview> reviews = scores.stream()
                .map(score -> new PortalInterviewQuestionReview(
                        score.getQuestionOrder(),
                        score.getQuestionText(),
                        score.getStudentAnswer(),
                        score.getScore() == null ? 0 : score.getScore().doubleValue(),
                        score.getAiFeedback()))
                .toList();
        List<InterviewTranscriptTurn> transcript = parseTranscript(record.getTranscriptJson());

        return new PortalInterviewReportResponse(
                report.getId(),
                record.getId(),
                record.getSubjectId(),
                subject == null ? "已删除学科" : subject.getName(),
                record.getDifficulty(),
                record.getQuestionCount() == null ? 0 : record.getQuestionCount(),
                round1(overall),
                record.getTotalDuration(),
                toShanghai(record.getCompletedAt()),
                trendDelta,
                radar.dimensions(),
                parseList(report.getStrengths(), new TypeReference<>() {
                }),
                parseList(report.getWeaknesses(), new TypeReference<>() {
                }),
                parseList(report.getSuggestions(), new TypeReference<>() {
                }),
                parseList(report.getImprovementCardsJson(), new TypeReference<>() {
                }),
                reviews,
                transcript,
                aiCoverage,
                radar.degraded());
    }

    private RadarData parseRadar(String radarJson, double overall) {
        if (radarJson == null || radarJson.isBlank()) {
            return new RadarData(fallbackDimensions(overall), true);
        }
        try {
            JsonNode root = objectMapper.readTree(radarJson);
            JsonNode dimensionsNode = root.path("dimensions");
            List<InterviewDimension> dimensions = new ArrayList<>();
            if (dimensionsNode.isArray()) {
                for (JsonNode node : dimensionsNode) {
                    String key = node.path("key").asText(null);
                    String name = node.path("name").asText(null);
                    double score = node.path("score").asDouble(0);
                    if (key != null && name != null) {
                        dimensions.add(new InterviewDimension(key, name,
                                round1(Math.max(0, Math.min(10, score)))));
                    }
                }
            }
            if (dimensions.isEmpty()) {
                return new RadarData(fallbackDimensions(overall), true);
            }
            return new RadarData(dimensions, root.path("degraded").asBoolean(false));
        } catch (Exception ex) {
            return new RadarData(fallbackDimensions(overall), true);
        }
    }

    private List<InterviewDimension> fallbackDimensions(double overall) {
        double score = round1(Math.max(0, Math.min(10, overall)));
        return List.of(
                new InterviewDimension("knowledge", "专业知识", score),
                new InterviewDimension("logic", "逻辑表达", score),
                new InterviewDimension("project", "项目经验", score),
                new InterviewDimension("problem_solving", "问题拆解", score),
                new InterviewDimension("communication", "沟通表达", score),
                new InterviewDimension("learning_potential", "学习潜力", score));
    }

    /* ---------------- P-I06 重新生成报告 ---------------- */

    public PortalInterviewReportResponse regenerate(Long studentId, Long reportId) {
        InterviewReport report = reportMapper.selectById(reportId);
        if (report == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报告不存在");
        }
        InterviewRecord record = recordMapper.selectById(report.getInterviewRecordId());
        if (record == null || !Objects.equals(record.getStudentId(), studentId)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "报告不存在");
        }
        List<InterviewQuestionScore> scores = scoreMapper.selectByRecordId(record.getId());
        List<InterviewAnswerItem> items = scores.stream()
                .map(score -> new InterviewAnswerItem(
                        score.getQuestionOrder(),
                        score.getQuestionText(),
                        null,
                        score.getStudentAnswer(),
                        score.getScore() == null ? 0 : score.getScore().doubleValue(),
                        score.getAiFeedback()))
                .toList();
        double overall = record.getOverallScore() == null ? 0 : record.getOverallScore().doubleValue();
        String transcriptText = formatTranscript(parseTranscript(record.getTranscriptJson()));
        InterviewReportData data = interviewAiService.generateReport(new InterviewReportInput(
                subjectName(record.getSubjectId()), record.getDifficulty(), overall, items, transcriptText));
        report.setRadarJson(serialize(Map.of("dimensions", data.dimensions(), "degraded", data.degraded())));
        report.setStrengths(serialize(data.strengths()));
        report.setWeaknesses(serialize(data.weaknesses()));
        report.setSuggestions(serialize(data.suggestions()));
        report.setImprovementCardsJson(serialize(data.improveCards()));
        report.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        reportMapper.updateById(report);
        return buildReportResponse(studentId, record, report);
    }

    /* ---------------- P-I07 记录 / P-I08 统计 ---------------- */

    public PageResult<PortalInterviewRecordItem> records(Long studentId, int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        IPage<InterviewRecordRow> result = recordMapper.selectPageWithSubject(
                new Page<>(safePage, safeSize), studentId);
        List<PortalInterviewRecordItem> list = result.getRecords().stream()
                .map(row -> new PortalInterviewRecordItem(
                        row.getId(),
                        row.getReportId(),
                        row.getSubjectId(),
                        row.getSubjectName(),
                        row.getDifficulty(),
                        row.getQuestionCount() == null ? 0 : row.getQuestionCount(),
                        row.getOverallScore() == null ? null : round1(row.getOverallScore().doubleValue()),
                        row.getTotalDuration(),
                        toShanghai(row.getCompletedAt()),
                        row.getReportId() != null))
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    public PortalInterviewStatsResponse stats(Long studentId) {
        InterviewStatsRow row = recordMapper.selectStats(studentId);
        long total = row == null || row.getTotal() == null ? 0 : row.getTotal();
        Double avg = row == null || row.getAvgScore() == null ? 0.0 : round1(row.getAvgScore().doubleValue());
        Double max = row == null || row.getMaxScore() == null ? 0.0 : round1(row.getMaxScore().doubleValue());
        long duration = row == null || row.getTotalDuration() == null ? 0 : row.getTotalDuration();
        return new PortalInterviewStatsResponse(total, avg, max, duration);
    }

    private String subjectName(Long subjectId) {
        Subject subject = subjectId == null ? null : subjectMapper.selectById(subjectId);
        return subject == null ? "该方向" : subject.getName();
    }

    /* ---------------- 工具 ---------------- */

    private String formatTranscript(List<InterviewTranscriptTurn> turns) {
        if (turns == null || turns.isEmpty()) {
            return "（无）";
        }
        StringBuilder builder = new StringBuilder();
        for (InterviewTranscriptTurn turn : turns) {
            String role = "ai".equals(turn.role()) ? "AI 面试官" : "候选人";
            String label = switch (turn.type()) {
                case "intro" -> "自我介绍/项目";
                case "follow_up" -> "追问";
                case "main" -> "主问题";
                case "reply" -> "回应";
                case "closing" -> "结束";
                default -> "";
            };
            builder.append(role).append("（").append(label).append("）：")
                    .append(turn.content()).append('\n');
        }
        return builder.toString();
    }

    private List<InterviewTranscriptTurn> parseTranscript(String transcriptJson) {
        if (transcriptJson == null || transcriptJson.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(transcriptJson, new TypeReference<>() {
            });
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String serialize(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalStateException("面试数据序列化失败", ex);
        }
    }

    private <T> List<T> parseList(String json, TypeReference<List<T>> type) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, type);
        } catch (Exception ex) {
            return List.of();
        }
    }

    private String nowTime() {
        return LocalDateTime.now(SHANGHAI).format(TIME_FORMAT);
    }

    private LocalDateTime toShanghai(LocalDateTime utc) {
        if (utc == null) {
            return null;
        }
        return utc.atZone(ZoneOffset.UTC).withZoneSameInstant(SHANGHAI).toLocalDateTime();
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String difficultyLabel(int difficulty) {
        return switch (difficulty) {
            case 1 -> "简单";
            case 3 -> "困难";
            default -> "中等";
        };
    }

    private record RadarData(List<InterviewDimension> dimensions, boolean degraded) {
    }
}

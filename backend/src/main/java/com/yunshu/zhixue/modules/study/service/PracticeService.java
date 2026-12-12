package com.yunshu.zhixue.modules.study.service;

import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.ai.dto.ShortAnswerGradeResult;
import com.yunshu.zhixue.modules.ai.service.ShortAnswerGradingService;
import com.yunshu.zhixue.modules.question.dto.PortalGradingQuestion;
import com.yunshu.zhixue.modules.question.dto.PortalPracticeQuestion;
import com.yunshu.zhixue.modules.question.service.PortalQuestionService;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeAiFeedback;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeAnswerItem;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeResult;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeStartRequest;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeSubmitRequest;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeSubmitResponse;
import com.yunshu.zhixue.modules.study.mapper.WrongQuestionMapper;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/** 刷题练习（P-P01 组卷、P-P02 判分与错题归集）。 */
@Service
public class PracticeService {

    private static final String SOURCE_QUESTION = "question";
    private static final String SOURCE_SUBJECT = "subject";
    private static final String SOURCE_WRONG_REDO = "wrong_redo";

    private static final int MODE_SEQUENTIAL = 1;
    private static final int MODE_RANDOM = 2;
    private static final int DEFAULT_COUNT = 50;
    private static final int MAX_COUNT = 50;
    private static final int MAX_ANSWERS = 100;
    private static final int MAX_DURATION_SECONDS = 86400;
    private static final int MAX_ANSWER_LENGTH = 10000;
    private static final int PASS_SCORE = 6;

    private static final int TYPE_SINGLE = 1;
    private static final int TYPE_MULTIPLE = 2;
    private static final int TYPE_JUDGE = 3;
    private static final int TYPE_SHORT = 4;

    private final PortalQuestionService portalQuestionService;
    private final ShortAnswerGradingService gradingService;
    private final WrongQuestionMapper wrongQuestionMapper;
    private final PracticeRecordWriter recordWriter;

    public PracticeService(PortalQuestionService portalQuestionService,
                           ShortAnswerGradingService gradingService,
                           WrongQuestionMapper wrongQuestionMapper,
                           PracticeRecordWriter recordWriter) {
        this.portalQuestionService = portalQuestionService;
        this.gradingService = gradingService;
        this.wrongQuestionMapper = wrongQuestionMapper;
        this.recordWriter = recordWriter;
    }

    /* ---------------- P-P01 开始练习 ---------------- */

    public PortalPracticeStartResponse start(Long studentId, PortalPracticeStartRequest request) {
        if (request == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请求参数不能为空");
        }
        String source = request.source() == null ? "" : request.source().trim().toLowerCase(Locale.ROOT);
        int mode = request.mode() == null ? MODE_SEQUENTIAL : request.mode();
        validateMode(mode);
        validateType(request.type());
        validateDifficulty(request.difficulty());

        return switch (source) {
            case SOURCE_QUESTION -> startFromQuestion(request);
            case SOURCE_SUBJECT -> startFromSubject(request, mode);
            case SOURCE_WRONG_REDO -> startFromWrongQuestions(studentId, request, mode);
            default -> throw new BusinessException(ErrorCode.PARAM_INVALID, "source 不合法");
        };
    }

    private PortalPracticeStartResponse startFromQuestion(PortalPracticeStartRequest request) {
        if (request.questionId() == null || request.questionId() <= 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "questionId 不合法");
        }
        PortalPracticeQuestion question = portalQuestionService.practiceQuestion(request.questionId());
        String title = question.stageName() == null ? "单题练习" : question.stageName();
        return new PortalPracticeStartResponse(
                request.practiceId(), title, List.of(question));
    }

    private PortalPracticeStartResponse startFromSubject(PortalPracticeStartRequest request, int mode) {
        validateId(request.subjectId(), "subjectId");
        validateId(request.stageId(), "stageId");
        int count = normalizeCount(request.count());
        List<PortalPracticeQuestion> questions = portalQuestionService.drawQuestions(
                request.subjectId(), request.stageId(), request.type(), request.difficulty(),
                count, mode == MODE_RANDOM);
        if (questions.isEmpty()) {
            throw new BusinessException(ErrorCode.QUESTION_POOL_INSUFFICIENT, "暂无可练习的题目");
        }
        String title;
        if (request.stageId() != null) {
            title = questions.get(0).stageName();
        } else if (request.subjectId() != null) {
            title = questions.get(0).subjectName();
        } else {
            title = "综合练习";
        }
        return new PortalPracticeStartResponse(
                request.practiceId(), title == null ? "综合练习" : title, questions);
    }

    private PortalPracticeStartResponse startFromWrongQuestions(Long studentId,
                                                                PortalPracticeStartRequest request,
                                                                int mode) {
        int count = normalizeCount(request.count());
        List<Long> questionIds = wrongQuestionMapper.selectPendingQuestionIds(studentId, count);
        if (questionIds.isEmpty()) {
            throw new BusinessException(ErrorCode.QUESTION_POOL_INSUFFICIENT, "暂无待复习的错题");
        }
        Map<Long, PortalPracticeQuestion> byId = new LinkedHashMap<>();
        for (PortalPracticeQuestion question : portalQuestionService.practiceQuestionsByIds(questionIds)) {
            byId.put(question.id(), question);
        }
        List<PortalPracticeQuestion> questions = new ArrayList<>(byId.size());
        for (Long questionId : questionIds) {
            PortalPracticeQuestion question = byId.get(questionId);
            if (question != null) {
                questions.add(question);
            }
        }
        if (questions.isEmpty()) {
            throw new BusinessException(ErrorCode.QUESTION_POOL_INSUFFICIENT, "暂无待复习的错题");
        }
        if (mode == MODE_RANDOM) {
            Collections.shuffle(questions);
        }
        return new PortalPracticeStartResponse(request.practiceId(), "错题重做", questions);
    }

    /* ---------------- P-P02 提交作答 ---------------- */

    public PortalPracticeSubmitResponse submit(Long studentId, PortalPracticeSubmitRequest request) {
        if (request == null || request.answers() == null || request.answers().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "作答不能为空");
        }
        if (request.answers().size() > MAX_ANSWERS) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "单次提交的作答数量超出上限");
        }
        int mode = request.mode() == null ? MODE_SEQUENTIAL : request.mode();
        validateMode(mode);

        List<SubmittedAnswer> submitted = normalizeAnswers(request.answers());
        if (submitted.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "作答不能为空");
        }

        List<Long> questionIds = submitted.stream().map(SubmittedAnswer::questionId).toList();
        Map<Long, PortalGradingQuestion> questions = new LinkedHashMap<>();
        for (PortalGradingQuestion question : portalQuestionService.gradingQuestions(questionIds)) {
            questions.put(question.id(), question);
        }
        if (questions.size() != questionIds.size()) {
            throw new BusinessException(ErrorCode.NOT_FOUND,
                    "作答中包含已不存在的题目，请重新开始练习");
        }

        List<PortalPracticeResult> results = new ArrayList<>(submitted.size());
        List<GradedAnswer> gradedAnswers = new ArrayList<>(submitted.size());
        for (SubmittedAnswer item : submitted) {
            PortalGradingQuestion question = questions.get(item.questionId());
            GradeOutcome outcome = grade(question, item.answer());
            results.add(new PortalPracticeResult(
                    question.id(), question.type(), outcome.correct(), outcome.score(),
                    outcome.answer(), question.analysis(), outcome.feedback(), outcome.degraded()));
            gradedAnswers.add(new GradedAnswer(
                    question.id(), outcome.correct(), item.answer(), item.durationSeconds()));
        }
        recordWriter.persist(studentId, mode, gradedAnswers);
        return new PortalPracticeSubmitResponse(results);
    }

    private List<SubmittedAnswer> normalizeAnswers(List<PortalPracticeAnswerItem> answers) {
        List<SubmittedAnswer> submitted = new ArrayList<>(answers.size());
        Set<Long> seen = new LinkedHashSet<>();
        for (PortalPracticeAnswerItem item : answers) {
            if (item == null || item.questionId() == null) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "questionId 不能为空");
            }
            if (!seen.add(item.questionId())) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "同一题目不能重复提交");
            }
            Integer duration = item.durationSeconds();
            if (duration != null && (duration < 0 || duration > MAX_DURATION_SECONDS)) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "作答时长不合法");
            }
            String answer = trimToNull(item.answer());
            if (answer == null) {
                // 未作答 / 空作答不上报、不判分、不落库（04 P-P02）
                continue;
            }
            if (answer.length() > MAX_ANSWER_LENGTH) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "作答内容不能超过 10000 个字符");
            }
            submitted.add(new SubmittedAnswer(item.questionId(), answer, duration));
        }
        return submitted;
    }

    private GradeOutcome grade(PortalGradingQuestion question, String studentAnswer) {
        Integer type = question.type();
        if (type == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "题目题型配置异常，无法判分");
        }
        return switch (type) {
            case TYPE_SINGLE -> gradeChoice(question, studentAnswer, true);
            case TYPE_MULTIPLE -> gradeChoice(question, studentAnswer, false);
            case TYPE_JUDGE -> gradeJudge(question, studentAnswer);
            case TYPE_SHORT -> gradeShort(question, studentAnswer);
            default -> throw new BusinessException(ErrorCode.INTERNAL_ERROR, "题目题型配置异常，无法判分");
        };
    }

    private GradeOutcome gradeChoice(PortalGradingQuestion question, String studentAnswer,
                                     boolean single) {
        TreeSet<String> correctKeys = new TreeSet<>();
        question.options().stream()
                .filter(option -> option.correct())
                .forEach(option -> correctKeys.add(option.key()));
        if (correctKeys.isEmpty() || (single && correctKeys.size() != 1)) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "题目选项配置异常，无法判分");
        }
        Set<String> selected = parseOptionKeys(studentAnswer);
        boolean correct = single
                ? selected.size() == 1 && selected.contains(correctKeys.first())
                : selected.equals(correctKeys);
        String answer = String.join(",", correctKeys);
        return new GradeOutcome(correct, correct ? 10 : 0, answer, null, false);
    }

    private GradeOutcome gradeJudge(PortalGradingQuestion question, String studentAnswer) {
        String correctAnswer = normalizeJudgeAnswer(question.answer());
        if (correctAnswer == null) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR, "判断题答案配置异常，无法判分");
        }
        String selected = normalizeJudgeAnswer(studentAnswer);
        boolean correct = correctAnswer.equals(selected);
        return new GradeOutcome(correct, correct ? 10 : 0, correctAnswer, null, false);
    }

    private GradeOutcome gradeShort(PortalGradingQuestion question, String studentAnswer) {
        ShortAnswerGradeResult graded = gradingService.grade(
                question.content(), question.answer(), studentAnswer, question.tags());
        boolean correct = graded.score() >= PASS_SCORE;
        PortalPracticeAiFeedback feedback = new PortalPracticeAiFeedback(
                graded.score(), graded.feedback(), graded.keyPoints(), graded.reference());
        return new GradeOutcome(correct, graded.score(), graded.reference(), feedback, graded.degraded());
    }

    /* ---------------- 工具 ---------------- */

    private Set<String> parseOptionKeys(String answer) {
        Set<String> keys = new TreeSet<>();
        String upper = answer.toUpperCase(Locale.ROOT);
        for (char ch : upper.toCharArray()) {
            if (ch >= 'A' && ch <= 'F') {
                keys.add(String.valueOf(ch));
            }
        }
        return keys;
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

    private int normalizeCount(Integer count) {
        if (count == null) {
            return DEFAULT_COUNT;
        }
        if (count < 1 || count > MAX_COUNT) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "count 需在 1~50 之间");
        }
        return count;
    }

    private void validateMode(int mode) {
        if (mode != MODE_SEQUENTIAL && mode != MODE_RANDOM) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "mode 只能为 1 顺序 / 2 随机");
        }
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

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record SubmittedAnswer(Long questionId, String answer, Integer durationSeconds) {
    }

    private record GradeOutcome(boolean correct, int score, String answer,
                                PortalPracticeAiFeedback feedback, boolean degraded) {
    }
}

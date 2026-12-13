package com.yunshu.zhixue.modules.ai.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.modules.ai.dto.GeneratedInterviewQuestion;
import com.yunshu.zhixue.modules.ai.dto.InterviewAnswerGrade;
import com.yunshu.zhixue.modules.ai.dto.InterviewAnswerItem;
import com.yunshu.zhixue.modules.ai.dto.InterviewDimension;
import com.yunshu.zhixue.modules.ai.dto.InterviewGradeInput;
import com.yunshu.zhixue.modules.ai.dto.InterviewImproveCard;
import com.yunshu.zhixue.modules.ai.dto.InterviewPoolQuestion;
import com.yunshu.zhixue.modules.ai.dto.InterviewQuestionGrade;
import com.yunshu.zhixue.modules.ai.dto.InterviewReportData;
import com.yunshu.zhixue.modules.ai.dto.InterviewReportInput;
import com.yunshu.zhixue.modules.ai.dto.InterviewStrength;
import com.yunshu.zhixue.modules.ai.dto.InterviewTurnDecision;
import com.yunshu.zhixue.modules.ai.dto.InterviewWeakness;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 面试 AI 能力：出题、逐题评分、报告生成（02 D15）。
 * 未配置或调用失败时：出题返回空（由调用方判断题库是否足够），评分/报告走本地规则降级并标记 degraded。
 */
@Service
public class InterviewAiService {

    private static final Logger log = LoggerFactory.getLogger(InterviewAiService.class);

    private static final Pattern PHRASE_SEPARATOR =
            Pattern.compile("[，。；、,.;:：!！?？\\n\\r\\t（）()【】\\[\\]“”\"'|/]+");
    private static final String[] STRUCTURE_KEYWORDS = {
            "首先", "其次", "最后", "第一", "第二", "第三", "因为", "所以", "例如", "比如",
            "总结", "项目", "结果", "方案", "步骤", "背景", "挑战", "落地", "优化"
    };
    private static final String[] PROJECT_KEYWORDS = {"项目", "实习", "落地", "上线", "结果", "指标", "团队"};

    private static final List<DimensionDef> DIMENSIONS = List.of(
            new DimensionDef("knowledge", "专业知识"),
            new DimensionDef("logic", "逻辑表达"),
            new DimensionDef("project", "项目经验"),
            new DimensionDef("problem_solving", "问题拆解"),
            new DimensionDef("communication", "沟通表达"),
            new DimensionDef("learning_potential", "学习潜力")
    );

    private static final Map<String, String> STRENGTH_TEXT = Map.of(
            "专业知识", "对核心技术概念理解准确，术语使用规范。",
            "逻辑表达", "回答结构清晰，能够分层展开观点。",
            "项目经验", "能结合真实项目说明背景、做法与结果。",
            "问题拆解", "面对复杂问题能拆出关键子问题。",
            "沟通表达", "表达自然，重点突出，节奏感好。",
            "学习潜力", "对新技术保持关注，愿意尝试与复盘。"
    );

    private static final Map<String, String[]> WEAK_TEXT = Map.of(
            "专业知识", new String[]{"部分核心概念的解释还不够准确，深度有待加强。", "建议围绕高频考点做主题式复习，并用一句话复述每个概念。"},
            "逻辑表达", new String[]{"回答层次感不足，信息点比较散。", "建议采用「结论先行 + 分点论证 + 总结」的结构组织回答。"},
            "项目经验", new String[]{"项目描述偏流程，缺少结果与个人贡献。", "建议用 STAR 法则补充背景、任务、行动与量化结果。"},
            "问题拆解", new String[]{"面对复杂问题时容易直接给结论。", "建议先复述问题、明确约束，再拆分关键子问题。"},
            "沟通表达", new String[]{"表达略显紧张，重点不够突出。", "建议先给结论，再用两到三个要点支撑。"},
            "学习潜力", new String[]{"对新技术的学习与实践描述较少。", "建议每周输出一次学习笔记或小实验，形成可讲述的积累。"}
    );

    private final AiChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final String questionSystemPrompt;
    private final String gradingSystemPrompt;
    private final String dialogueSystemPrompt;
    private final String batchGradingSystemPrompt;
    private final String reportSystemPrompt;

    public InterviewAiService(AiChatClient chatClient, ObjectMapper objectMapper) {
        this.chatClient = chatClient;
        this.objectMapper = objectMapper;
        this.questionSystemPrompt = loadPrompt("prompts/interview-questions.md");
        this.gradingSystemPrompt = loadPrompt("prompts/interview-answer-grading.md");
        this.dialogueSystemPrompt = loadPrompt("prompts/interview-dialogue.md");
        this.batchGradingSystemPrompt = loadPrompt("prompts/interview-batch-grading.md");
        this.reportSystemPrompt = loadPrompt("prompts/interview-report.md");
    }

    public boolean aiConfigured() {
        return chatClient.configured();
    }

    /* ---------------- 出题 ---------------- */

    public List<GeneratedInterviewQuestion> generateQuestions(String subjectName, int difficulty,
                                                             int count, List<String> existingContents) {
        if (!chatClient.configured() || count <= 0) {
            return List.of();
        }
        try {
            String content = chatClient.complete(questionSystemPrompt,
                    questionUserPrompt(subjectName, difficulty, count, existingContents), 0.7);
            return parseQuestions(content, count, existingContents);
        } catch (Exception ex) {
            log.warn("AI 面试出题失败: {}", ex.getMessage());
            return List.of();
        }
    }

    private String questionUserPrompt(String subjectName, int difficulty, int count,
                                      List<String> existingContents) {
        StringBuilder existing = new StringBuilder();
        if (existingContents == null || existingContents.isEmpty()) {
            existing.append("（无）");
        } else {
            int index = 1;
            for (String content : existingContents) {
                existing.append(index++).append(". ").append(content).append('\n');
            }
        }
        return """
                学科：%s
                难度：%d（%s）
                需要生成：%d 道面试题

                已有题目（避免重复）：
                %s
                """.formatted(subjectName, difficulty, difficultyLabel(difficulty), count, existing);
    }

    private List<GeneratedInterviewQuestion> parseQuestions(String content, int count,
                                                            List<String> existingContents) {
        JsonNode root = parseJson(content);
        if (root == null) return List.of();
        JsonNode questions = root.path("questions");
        if (!questions.isArray()) return List.of();
        Set<String> existing = new LinkedHashSet<>();
        if (existingContents != null) {
            existingContents.stream().map(this::normalizeContent).filter(s -> !s.isEmpty()).forEach(existing::add);
        }
        List<GeneratedInterviewQuestion> result = new ArrayList<>();
        for (JsonNode item : questions) {
            String question = textOf(item.path("content"));
            if (question == null) continue;
            String normalized = normalizeContent(question);
            if (normalized.isEmpty() || existing.contains(normalized)) continue;
            existing.add(normalized);
            result.add(new GeneratedInterviewQuestion(
                    question,
                    textOf(item.path("referenceAnswer")),
                    textOf(item.path("topic")),
                    textOf(item.path("tags"))));
            if (result.size() >= count) break;
        }
        return result;
    }

    /* ---------------- 面试官对话决策 ---------------- */

    /**
     * 根据完整对话与剩余题池决定：追问 / 下一道主问题 / 结束。
     * 未配置或调用失败时使用规则决策（顺序选题、不追问），标记 degraded。
     */
    public InterviewTurnDecision decideTurn(String subjectName, int difficulty, int mainCount,
                                            int askedMain, String transcriptText,
                                            List<InterviewPoolQuestion> pool,
                                            boolean introStage, boolean followUpUsed) {
        if (!chatClient.configured() || pool == null || pool.isEmpty()) {
            return fallbackDecision(mainCount, askedMain, pool);
        }
        try {
            String content = chatClient.complete(dialogueSystemPrompt,
                    dialogueUserPrompt(subjectName, difficulty, mainCount, askedMain,
                            transcriptText, pool, introStage, followUpUsed), 0.7);
            InterviewTurnDecision decision = parseDecision(content);
            return decision != null ? decision : fallbackDecision(mainCount, askedMain, pool);
        } catch (Exception ex) {
            log.warn("AI 面试官对话决策失败，使用规则对话: {}", ex.getMessage());
            return fallbackDecision(mainCount, askedMain, pool);
        }
    }

    private String dialogueUserPrompt(String subjectName, int difficulty, int mainCount, int askedMain,
                                      String transcriptText, List<InterviewPoolQuestion> pool,
                                      boolean introStage, boolean followUpUsed) {
        StringBuilder poolText = new StringBuilder();
        for (InterviewPoolQuestion question : pool) {
            poolText.append('[').append(question.index()).append("] ")
                    .append(question.content());
            if (question.topic() != null) {
                poolText.append("（主题：").append(question.topic()).append('）');
            }
            if (question.tags() != null) {
                poolText.append("（标签：").append(question.tags()).append('）');
            }
            poolText.append('\n');
        }
        return """
                学科：%s
                难度：%d（%s）
                主问题总数：%d，已问主问题数：%d
                当前阶段：%s
                当前阶段是否已经追问过：%s

                完整对话：
                %s

                剩余题池：
                %s
                """.formatted(subjectName, difficulty, difficultyLabel(difficulty), mainCount, askedMain,
                introStage ? "自我介绍/项目阶段" : "主问题阶段",
                followUpUsed ? "是" : "否",
                nullToDash(transcriptText), poolText.length() == 0 ? "（无）" : poolText.toString());
    }

    private InterviewTurnDecision parseDecision(String content) {
        JsonNode root = parseJson(content);
        if (root == null) return null;
        String action = textOf(root.path("action"));
        if (!InterviewTurnDecision.ACTION_FOLLOW_UP.equals(action)
                && !InterviewTurnDecision.ACTION_NEXT_QUESTION.equals(action)
                && !InterviewTurnDecision.ACTION_FINISH.equals(action)) {
            return null;
        }
        String reply = textOf(root.path("reply"));
        if (reply == null) {
            reply = "好的，我们继续。";
        }
        String followUp = textOf(root.path("followUpQuestion"));
        if (InterviewTurnDecision.ACTION_FOLLOW_UP.equals(action) && followUp == null) {
            return null;
        }
        Integer questionIndex = null;
        JsonNode indexNode = root.path("questionIndex");
        if (indexNode.isNumber()) {
            questionIndex = indexNode.asInt();
        }
        return new InterviewTurnDecision(reply, action, questionIndex, followUp, false);
    }

    private InterviewTurnDecision fallbackDecision(int mainCount, int askedMain,
                                                   List<InterviewPoolQuestion> pool) {
        if (askedMain >= mainCount || pool == null || pool.isEmpty()) {
            return new InterviewTurnDecision(
                    "好的，今天的面试就到这里。感谢你的参与，我正在为你整理面试报告。",
                    InterviewTurnDecision.ACTION_FINISH, null, null, true);
        }
        return new InterviewTurnDecision(
                "好的，了解了。我们继续下一题。",
                InterviewTurnDecision.ACTION_NEXT_QUESTION, 0, null, true);
    }

    /* ---------------- 结束面试批量评分 ---------------- */

    /** 面试结束后一次性对全部已问主问题评分；未配置或失败时逐题规则降级。 */
    public List<InterviewQuestionGrade> gradeBatch(String subjectName, int difficulty,
                                                   String transcriptText,
                                                   List<InterviewGradeInput> answers) {
        if (answers == null || answers.isEmpty()) {
            return List.of();
        }
        if (!chatClient.configured()) {
            return fallbackBatch(answers);
        }
        try {
            String content = chatClient.complete(batchGradingSystemPrompt,
                    batchGradingUserPrompt(subjectName, difficulty, transcriptText, answers));
            List<InterviewQuestionGrade> parsed = parseBatchGrades(content, answers);
            return parsed != null ? parsed : fallbackBatch(answers);
        } catch (Exception ex) {
            log.warn("AI 面试批量评分失败，降级规则评分: {}", ex.getMessage());
            return fallbackBatch(answers);
        }
    }

    private String batchGradingUserPrompt(String subjectName, int difficulty, String transcriptText,
                                          List<InterviewGradeInput> answers) {
        StringBuilder main = new StringBuilder();
        for (InterviewGradeInput answer : answers) {
            main.append("第 ").append(answer.order()).append(" 题：")
                    .append(nullToDash(answer.question())).append('\n');
            main.append("参考答案：").append(nullToDash(answer.referenceAnswer())).append('\n');
            main.append("候选人回答：").append(nullToDash(answer.studentAnswer())).append("\n\n");
        }
        return """
                学科：%s
                难度：%d（%s）

                完整对话（含自我介绍/项目/追问）：
                %s

                需要评分的主问题：
                %s
                """.formatted(subjectName, difficulty, difficultyLabel(difficulty),
                nullToDash(transcriptText), main);
    }

    private List<InterviewQuestionGrade> parseBatchGrades(String content,
                                                          List<InterviewGradeInput> answers) {
        JsonNode root = parseJson(content);
        if (root == null) return null;
        JsonNode results = root.path("results");
        if (!results.isArray()) return null;
        Map<Integer, JsonNode> byOrder = new LinkedHashMap<>();
        for (JsonNode node : results) {
            JsonNode orderNode = node.path("order");
            if (orderNode.isNumber()) {
                byOrder.put(orderNode.asInt(), node);
            }
        }
        if (byOrder.isEmpty()) return null;
        List<InterviewQuestionGrade> grades = new ArrayList<>();
        for (InterviewGradeInput answer : answers) {
            JsonNode node = byOrder.get(answer.order());
            if (node == null) {
                grades.add(fallbackFor(answer));
                continue;
            }
            Double score = scoreOf(node.path("score"));
            if (score == null) {
                grades.add(fallbackFor(answer));
                continue;
            }
            String feedback = textOf(node.path("feedback"));
            if (feedback == null) {
                feedback = "AI 已完成本题评分。";
            }
            List<String> points = stringList(node.path("referencePoints"));
            if (points.isEmpty()) {
                points = referencePoints(answer.referenceAnswer());
            }
            grades.add(new InterviewQuestionGrade(answer.order(),
                    round1(clampScore(score)), feedback, false, points));
        }
        return grades;
    }

    private List<InterviewQuestionGrade> fallbackBatch(List<InterviewGradeInput> answers) {
        List<InterviewQuestionGrade> grades = new ArrayList<>();
        for (InterviewGradeInput answer : answers) {
            grades.add(fallbackFor(answer));
        }
        return grades;
    }

    private InterviewQuestionGrade fallbackFor(InterviewGradeInput answer) {
        String studentAnswer = trimToNull(answer.studentAnswer());
        if (studentAnswer == null) {
            return new InterviewQuestionGrade(answer.order(), 0,
                    "本题未作答，建议围绕题干给出核心结论与关键做法。", true,
                    referencePoints(answer.referenceAnswer()));
        }
        InterviewAnswerGrade grade = fallbackGrade(answer.referenceAnswer(), studentAnswer);
        return new InterviewQuestionGrade(answer.order(), grade.score(), grade.feedback(),
                true, grade.referencePoints());
    }

    /* ---------------- 逐题评分 ---------------- */

    public InterviewAnswerGrade gradeAnswer(String subjectName, int difficulty, String question,
                                            String referenceAnswer, String studentAnswer) {
        String answer = trimToNull(studentAnswer);
        if (answer == null) {
            List<String> points = referencePoints(referenceAnswer);
            return new InterviewAnswerGrade(0.0, "本题未作答，建议围绕题干给出核心结论与关键做法。", true, points);
        }
        if (!chatClient.configured()) {
            return fallbackGrade(referenceAnswer, answer);
        }
        try {
            String content = chatClient.complete(gradingSystemPrompt,
                    gradingUserPrompt(subjectName, difficulty, question, referenceAnswer, answer));
            InterviewAnswerGrade parsed = parseGrade(content, referenceAnswer);
            return parsed != null ? parsed : fallbackGrade(referenceAnswer, answer);
        } catch (Exception ex) {
            log.warn("AI 面试评分失败，降级规则评分: {}", ex.getMessage());
            return fallbackGrade(referenceAnswer, answer);
        }
    }

    private String gradingUserPrompt(String subjectName, int difficulty, String question,
                                     String referenceAnswer, String studentAnswer) {
        return """
                学科：%s
                难度：%d（%s）
                题干：
                %s

                参考答案要点：
                %s

                候选人回答：
                %s
                """.formatted(subjectName, difficulty, difficultyLabel(difficulty),
                nullToDash(question), nullToDash(referenceAnswer), studentAnswer);
    }

    private InterviewAnswerGrade parseGrade(String content, String referenceAnswer) {
        JsonNode root = parseJson(content);
        if (root == null) return null;
        Double score = scoreOf(root.path("score"));
        if (score == null) return null;
        String feedback = textOf(root.path("feedback"));
        if (feedback == null) {
            feedback = "AI 已完成本题评分。";
        }
        List<String> points = stringList(root.path("referencePoints"));
        if (points.isEmpty()) {
            points = referencePoints(referenceAnswer);
        }
        return new InterviewAnswerGrade(round1(clampScore(score)), feedback, false, points);
    }

    private InterviewAnswerGrade fallbackGrade(String referenceAnswer, String answer) {
        List<String> points = referencePoints(referenceAnswer);
        int length = answer.length();
        int score;
        if (length < 20) score = 3;
        else if (length < 50) score = 4;
        else if (length < 90) score = 5;
        else if (length < 150) score = 6;
        else if (length < 240) score = 7;
        else score = 8;
        int structureHits = countKeywords(answer, STRUCTURE_KEYWORDS);
        score += Math.min(2, structureHits / 3);
        int referenceHits = (int) points.stream().filter(answer::contains).count();
        score += Math.min(2, referenceHits);
        if (length < 10) score = Math.min(score, 2);
        score = (int) Math.max(0, Math.min(10, score));
        String feedback;
        if (score >= 8) {
            feedback = "回答覆盖较完整，逻辑清晰，能结合具体做法展开，整体表现优秀。";
        } else if (score >= 6) {
            feedback = "核心思路基本正确，但部分关键点还可以补充具体细节或案例。";
        } else if (score >= 4) {
            feedback = "回答偏简略，建议先给结论，再分点展开关键做法与结果。";
        } else {
            feedback = "回答内容较少，建议围绕题干拆解关键点，并用结构化方式补充说明。";
        }
        return new InterviewAnswerGrade(score, feedback, true, points);
    }

    /* ---------------- 报告生成 ---------------- */

    public InterviewReportData generateReport(InterviewReportInput input) {
        if (!chatClient.configured()) {
            return fallbackReport(input);
        }
        try {
            String content = chatClient.complete(reportSystemPrompt, reportUserPrompt(input));
            InterviewReportData parsed = parseReport(content);
            return parsed != null ? parsed : fallbackReport(input);
        } catch (Exception ex) {
            log.warn("AI 面试报告生成失败，降级规则报告: {}", ex.getMessage());
            return fallbackReport(input);
        }
    }

    private String reportUserPrompt(InterviewReportInput input) {
        StringBuilder answers = new StringBuilder();
        List<InterviewAnswerItem> items = input.answers() == null ? List.of() : input.answers();
        for (InterviewAnswerItem item : items) {
            answers.append("第 ").append(item.order()).append(" 题：").append(nullToDash(item.question())).append('\n');
            answers.append("参考答案：").append(nullToDash(item.referenceAnswer())).append('\n');
            answers.append("候选人回答：").append(nullToDash(item.studentAnswer())).append('\n');
            answers.append("本题得分：").append(round1(item.score())).append('\n');
            answers.append("本题反馈：").append(nullToDash(item.feedback())).append("\n\n");
        }
        return """
                学科：%s
                难度：%d（%s）
                综合评分：%.1f / 10
                答题数量：%d

                完整对话（含自我介绍/项目/追问）：
                %s

                主问题逐题问答：
                %s
                """.formatted(input.subjectName(), input.difficulty(), difficultyLabel(input.difficulty()),
                round1(input.overallScore()), items.size(), nullToDash(input.transcriptText()), answers);
    }

    private InterviewReportData parseReport(String content) {
        JsonNode root = parseJson(content);
        if (root == null) return null;
        JsonNode dimsNode = root.path("dimensions");
        if (!dimsNode.isArray() || dimsNode.size() != DIMENSIONS.size()) return null;
        Map<String, Double> byKey = new LinkedHashMap<>();
        for (JsonNode node : dimsNode) {
            String key = textOf(node.path("key"));
            Double score = scoreOf(node.path("score"));
            if (key != null && score != null) {
                byKey.put(key, round1(clampScore(score)));
            }
        }
        List<InterviewDimension> dimensions = new ArrayList<>();
        for (DimensionDef def : DIMENSIONS) {
            Double score = byKey.get(def.key());
            if (score == null) return null;
            dimensions.add(new InterviewDimension(def.key(), def.name(), score));
        }

        List<InterviewStrength> strengths = new ArrayList<>();
        for (JsonNode node : root.path("strengths")) {
            String name = textOf(node.path("name"));
            String text = textOf(node.path("text"));
            if (name != null && text != null) {
                strengths.add(new InterviewStrength(name, text));
            }
        }
        List<InterviewWeakness> weaknesses = new ArrayList<>();
        for (JsonNode node : root.path("weaknesses")) {
            String name = textOf(node.path("name"));
            String problem = textOf(node.path("problem"));
            String advice = textOf(node.path("advice"));
            if (name != null && problem != null && advice != null) {
                weaknesses.add(new InterviewWeakness(name, problem, advice));
            }
        }
        List<String> suggestions = stringList(root.path("suggestions"));
        List<InterviewImproveCard> cards = new ArrayList<>();
        for (JsonNode node : root.path("improveCards")) {
            String icon = textOf(node.path("icon"));
            String title = textOf(node.path("title"));
            String text = textOf(node.path("text"));
            if (title != null && text != null) {
                cards.add(new InterviewImproveCard(icon == null ? "sparkles" : icon, title, text));
            }
        }
        if (strengths.isEmpty() || weaknesses.isEmpty() || suggestions.isEmpty() || cards.size() < 3) {
            return null;
        }
        return new InterviewReportData(dimensions, strengths, weaknesses, suggestions, cards, false);
    }

    private InterviewReportData fallbackReport(InterviewReportInput input) {
        List<InterviewAnswerItem> answers = input.answers() == null ? List.of() : input.answers();
        double overall = clampScore(input.overallScore());
        double avgLength = averageLength(answers);
        double structure = averageStructure(answers);
        double project = averageProject(answers);
        double coverage = averageCoverage(answers);

        double[] raw = {
                overall + 0.4 + coverage * 0.4,
                overall + 0.1 + structure * 0.6,
                overall - 0.4 + project * 0.5,
                overall + 0.2 + structure * 0.3,
                overall + 0.1 + structure * 0.4,
                overall + 0.2 + (avgLength >= 80 ? 0.3 : 0.0)
        };
        List<InterviewDimension> dimensions = new ArrayList<>();
        for (int i = 0; i < DIMENSIONS.size(); i++) {
            DimensionDef def = DIMENSIONS.get(i);
            dimensions.add(new InterviewDimension(def.key(), def.name(),
                    round1(Math.max(3.0, Math.min(10.0, raw[i])))));
        }
        List<InterviewDimension> ranked = dimensions.stream()
                .sorted((a, b) -> Double.compare(b.score(), a.score()))
                .toList();
        List<InterviewStrength> strengths = ranked.stream()
                .limit(2)
                .map(dim -> new InterviewStrength(dim.name(),
                        STRENGTH_TEXT.getOrDefault(dim.name(), "表现稳定，继续保持。"))).toList();
        List<InterviewDimension> bottom = new ArrayList<>(
                ranked.subList(Math.max(0, ranked.size() - 2), ranked.size()));
        Collections.reverse(bottom);
        List<InterviewWeakness> weaknesses = bottom.stream()
                .map(dim -> {
                    String[] text = WEAK_TEXT.getOrDefault(dim.name(),
                            new String[]{"仍有提升空间。", "建议围绕薄弱环节做针对性练习。"});
                    return new InterviewWeakness(dim.name(), text[0], text[1]);
                }).toList();
        String weakest = ranked.get(ranked.size() - 1).name();
        String subject = input.subjectName() == null ? "该方向" : input.subjectName();
        List<String> suggestions = List.of(
                "优先补强「" + weakest + "」，围绕" + subject + "整理 10 个高频问题的答题提纲。",
                "回答时采用 STAR 结构：先讲背景与任务，再说明你的行动，最后用数据或结果收尾。",
                "把本次报告中的待提升项带回真实项目或练习中验证，形成「练习 → 复盘 → 再练」的闭环。");
        List<InterviewImproveCard> cards = List.of(
                new InterviewImproveCard("book", "推荐题目",
                        "回到题库完成「" + subject + "」相关的 2 个阶段练习，重点复盘错题。"),
                new InterviewImproveCard("graduation", "推荐课程",
                        "在学习路线中挑一门匹配薄弱维度的课程，学完并标记进度。"),
                new InterviewImproveCard("mic", "推荐再次面试",
                        "建议 3 天后以「" + difficultyLabel(input.difficulty()) + "」难度再测一次，与本报告对比成长趋势。"));
        return new InterviewReportData(dimensions, strengths, weaknesses, suggestions, cards, true);
    }

    private double averageLength(List<InterviewAnswerItem> answers) {
        if (answers.isEmpty()) return 0;
        return answers.stream()
                .mapToInt(item -> item.studentAnswer() == null ? 0 : item.studentAnswer().length())
                .average().orElse(0);
    }

    private double averageStructure(List<InterviewAnswerItem> answers) {
        if (answers.isEmpty()) return 0;
        return answers.stream()
                .mapToDouble(item -> item.studentAnswer() == null ? 0
                        : Math.min(1.0, countKeywords(item.studentAnswer(), STRUCTURE_KEYWORDS) / 5.0))
                .average().orElse(0);
    }

    private double averageProject(List<InterviewAnswerItem> answers) {
        if (answers.isEmpty()) return 0;
        return answers.stream()
                .mapToDouble(item -> item.studentAnswer() != null
                        && countKeywords(item.studentAnswer(), PROJECT_KEYWORDS) > 0 ? 1 : 0)
                .average().orElse(0);
    }

    private double averageCoverage(List<InterviewAnswerItem> answers) {
        if (answers.isEmpty()) return 0;
        double total = 0;
        int counted = 0;
        for (InterviewAnswerItem item : answers) {
            List<String> points = referencePoints(item.referenceAnswer());
            if (points.isEmpty() || item.studentAnswer() == null) continue;
            long hits = points.stream().filter(item.studentAnswer()::contains).count();
            total += hits * 1.0 / points.size();
            counted++;
        }
        return counted == 0 ? 0 : total / counted;
    }

    /* ---------------- 工具 ---------------- */

    private List<String> referencePoints(String referenceAnswer) {
        String reference = trimToNull(referenceAnswer);
        if (reference == null) return List.of();
        Set<String> points = new LinkedHashSet<>();
        Arrays.stream(PHRASE_SEPARATOR.split(reference))
                .map(String::trim)
                .filter(value -> value.length() >= 2)
                .map(value -> value.length() > 30 ? value.substring(0, 30) : value)
                .forEach(points::add);
        if (points.isEmpty()) {
            points.add(reference.length() > 30 ? reference.substring(0, 30) : reference);
        }
        return points.stream().limit(4).toList();
    }

    private int countKeywords(String text, String[] keywords) {
        if (text == null) return 0;
        int hits = 0;
        for (String keyword : keywords) {
            if (text.contains(keyword)) hits++;
        }
        return hits;
    }

    private List<String> stringList(JsonNode node) {
        List<String> result = new ArrayList<>();
        if (node.isArray()) {
            for (JsonNode item : node) {
                String value = textOf(item);
                if (value != null) result.add(value);
            }
        } else {
            String value = textOf(node);
            if (value != null) result.add(value);
        }
        return result;
    }

    private Double scoreOf(JsonNode node) {
        if (node.isNumber()) return node.asDouble();
        if (node.isTextual()) {
            try {
                return Double.parseDouble(node.asText().trim());
            } catch (NumberFormatException ex) {
                return null;
            }
        }
        return null;
    }

    private String textOf(JsonNode node) {
        if (node == null || node.isMissingNode() || node.isNull()) return null;
        if (!node.isValueNode()) return null;
        String value = node.asText();
        return value == null || value.isBlank() ? null : value.trim();
    }

    private JsonNode parseJson(String content) {
        if (content == null) return null;
        int start = content.indexOf('{');
        int end = content.lastIndexOf('}');
        if (start < 0 || end <= start) return null;
        try {
            return objectMapper.readTree(content.substring(start, end + 1));
        } catch (IOException ex) {
            return null;
        }
    }

    private String normalizeContent(String content) {
        return content == null ? "" : content.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    private double clampScore(double score) {
        return Math.max(0, Math.min(10, score));
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private String nullToDash(String value) {
        return value == null || value.isBlank() ? "（无）" : value;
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

    private String loadPrompt(String path) {
        try {
            return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException ex) {
            throw new IllegalStateException("面试提示词加载失败: " + path, ex);
        }
    }

    private record DimensionDef(String key, String name) {
    }
}

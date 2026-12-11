package com.yunshu.zhixue.modules.question.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.FileErrorItem;
import com.yunshu.zhixue.modules.question.dto.QuestionImportOption;
import com.yunshu.zhixue.modules.question.dto.QuestionImportParsedRow;
import com.yunshu.zhixue.modules.question.dto.QuestionImportPayload;
import com.yunshu.zhixue.modules.question.dto.QuestionImportPreviewResponse;
import com.yunshu.zhixue.modules.question.dto.QuestionImportResult;
import com.yunshu.zhixue.modules.question.dto.QuestionImportWarning;
import com.yunshu.zhixue.modules.question.dto.QuestionRow;
import com.yunshu.zhixue.modules.question.entity.Question;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionOptionMapper;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.StageMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import com.yunshu.zhixue.modules.system.service.OperationLogPublisher;
import com.yunshu.zhixue.security.SecurityUtils;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/** 题库 Excel 导入 / 导出与模板（A-Q12~A-Q15）。 */
@Service
public class QuestionImportService {

    private static final String PREVIEW_PREFIX = "question:import:preview:";
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);
    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 500;
    private static final int MAX_EXPORT_ROWS = 10000;
    private static final int WARNING_LIMIT = 200;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String[] OPTION_KEYS = {"A", "B", "C", "D", "E", "F"};
    private static final String[] HEADERS = {
            "题干", "学科", "阶段", "题型", "难度",
            "选项A", "选项B", "选项C", "选项D", "选项E", "选项F",
            "正确答案", "解析", "标签"
    };
    private static final List<String> REQUIRED_HEADERS =
            List.of("学科", "阶段", "题干", "题型", "难度");

    private final QuestionMapper questionMapper;
    private final QuestionOptionMapper questionOptionMapper;
    private final StageMapper stageMapper;
    private final SubjectMapper subjectMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final OperationLogPublisher operationLogPublisher;

    public QuestionImportService(QuestionMapper questionMapper,
                                 QuestionOptionMapper questionOptionMapper,
                                 StageMapper stageMapper,
                                 SubjectMapper subjectMapper,
                                 StringRedisTemplate redis,
                                 ObjectMapper objectMapper,
                                 OperationLogPublisher operationLogPublisher) {
        this.questionMapper = questionMapper;
        this.questionOptionMapper = questionOptionMapper;
        this.stageMapper = stageMapper;
        this.subjectMapper = subjectMapper;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.operationLogPublisher = operationLogPublisher;
    }

    /* ---------------- A-Q12 导入预览 ---------------- */

    public QuestionImportPreviewResponse preview(MultipartFile file) {
        validateFile(file);
        WorkbookParseResult parseResult = parseWorkbook(file);
        if (!parseResult.errors().isEmpty()) {
            throw new BusinessException(ErrorCode.IMPORT_INVALID,
                    "导入文件校验未通过（共 " + parseResult.errors().size() + " 处问题），请修正后重新上传",
                    null, parseResult.errors());
        }

        String token = UUID.randomUUID().toString().replace("-", "");
        QuestionImportPayload payload = new QuestionImportPayload(
                file.getOriginalFilename(),
                parseResult.rows().stream()
                        .map(row -> new QuestionImportParsedRow(
                                row.row(), row.stageId(), row.type(), row.difficulty(),
                                row.content(), row.answer(), row.analysis(), row.tags(), row.options()))
                        .toList());
        cachePreview(token, payload);

        List<QuestionImportWarning> warnings = parseResult.warnings().stream()
                .limit(WARNING_LIMIT)
                .map(warning -> new QuestionImportWarning(warning.row(), warning.reason()))
                .toList();
        return new QuestionImportPreviewResponse(
                file.getOriginalFilename(),
                file.getSize(),
                parseResult.totalRows(),
                parseResult.rows().size(),
                parseResult.warnings().size(),
                warnings,
                token);
    }

    /* ---------------- A-Q13 导入确认 ---------------- */

    @Transactional
    public QuestionImportResult confirm(String previewToken) {
        String key = previewKey(previewToken.trim());
        String json = redis.opsForValue().getAndDelete(key);
        if (json == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预览已失效，请重新上传文件");
        }
        QuestionImportPayload payload;
        try {
            payload = objectMapper.readValue(json, QuestionImportPayload.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预览已失效，请重新上传文件");
        }

        Set<Long> stageIds = payload.rows().stream()
                .map(QuestionImportParsedRow::stageId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (!stageIds.isEmpty() && stageMapper.selectBatchIds(stageIds).size() != stageIds.size()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "阶段信息已变更，请重新上传预览");
        }

        LocalDateTime now = nowUtc();
        for (QuestionImportParsedRow row : payload.rows()) {
            Question question = new Question();
            question.setStageId(row.stageId());
            question.setType(row.type());
            question.setDifficulty(row.difficulty());
            question.setContent(row.content());
            question.setAnswer(row.answer());
            question.setAnalysis(row.analysis());
            question.setTags(row.tags());
            question.setStatus(3);
            question.setCreatedAt(now);
            question.setUpdatedAt(now);
            questionMapper.insert(question);
            if (row.options() != null) {
                for (QuestionImportOption option : row.options()) {
                    QuestionOption entity = new QuestionOption();
                    entity.setQuestionId(question.getId());
                    entity.setOptionKey(option.key());
                    entity.setOptionText(option.text());
                    entity.setIsCorrect(option.correct() ? 1 : 0);
                    entity.setSortOrder(option.sortOrder());
                    entity.setCreatedAt(now);
                    entity.setUpdatedAt(now);
                    try {
                        questionOptionMapper.insert(entity);
                    } catch (DuplicateKeyException ex) {
                        throw new BusinessException(ErrorCode.IMPORT_INVALID,
                                "第 " + row.row() + " 行选项重复，请重新上传");
                    }
                }
            }
        }

        publishImportLog(payload.fileName(), payload.rows().size());
        return new QuestionImportResult(payload.rows().size());
    }

    /* ---------------- A-Q14 导入模板 ---------------- */

    public byte[] buildTemplate() {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("题目数据");
            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                header.createCell(i).setCellValue(HEADERS[i]);
                sheet.setColumnWidth(i, (i == 0 ? 40 : 18) * 256);
            }
            writeRow(sheet.createRow(1), new String[]{
                    "Java 中哪个不是集合框架的类型？", "AI应用与智能体开发", "AI工程化-基础与项目实战",
                    "单选", "简单", "List", "Set", "Map", "Queue", "", "", "C",
                    "Map 与 Collection 是并列接口", "JavaSE基础"
            });
            writeRow(sheet.createRow(2), new String[]{
                    "以下哪些属于集合的特点？", "AI应用与智能体开发", "AI工程化-基础与项目实战",
                    "多选", "中等", "元素可重复", "长度可变", "有索引", "线程安全", "", "", "A,B,C",
                    "集合长度可变，List 支持重复与索引", "JavaSE基础"
            });
            writeRow(sheet.createRow(3), new String[]{
                    "List 集合不允许存储重复元素。", "AI应用与智能体开发", "AI工程化-基础与项目实战",
                    "判断", "简单", "", "", "", "", "", "", "错误",
                    "List 允许重复元素", "JavaSE基础"
            });
            writeRow(sheet.createRow(4), new String[]{
                    "请简述 Maven 的作用。", "AI应用与智能体开发", "AI工程化-基础与项目实战",
                    "简答", "中等", "", "", "", "", "", "",
                    "Maven 是项目构建与依赖管理工具，统一管理依赖、编译、打包与生命周期。",
                    "考察构建工具理解", "Maven基础"
            });
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    /* ---------------- A-Q15 导出 ---------------- */

    public byte[] export(String keyword, Long subjectId, Long stageId, Integer type,
                         Integer difficulty, Integer status) {
        List<QuestionRow> rows = questionMapper.selectForExport(
                trimToNull(keyword), subjectId, stageId, type, difficulty, status);
        if (rows.size() > MAX_EXPORT_ROWS) {
            throw new BusinessException(ErrorCode.PARAM_INVALID,
                    "导出数据超过 1 万行，请缩小筛选范围");
        }
        Map<Long, List<QuestionOption>> optionsByQuestion = rows.isEmpty()
                ? Map.of()
                : questionOptionMapper.selectActiveByQuestionIds(
                        rows.stream().map(QuestionRow::getId).toList()).stream()
                .collect(Collectors.groupingBy(QuestionOption::getQuestionId));

        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("题目数据");
            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                header.createCell(i).setCellValue(HEADERS[i]);
                sheet.setColumnWidth(i, (i == 0 ? 40 : 18) * 256);
            }
            int rowIndex = 1;
            for (QuestionRow question : rows) {
                Row row = sheet.createRow(rowIndex++);
                List<QuestionOption> options = optionsByQuestion.getOrDefault(question.getId(), List.of());
                String[] values = new String[HEADERS.length];
                values[0] = question.getContent();
                values[1] = question.getSubjectName();
                values[2] = question.getStageName();
                values[3] = typeLabel(question.getType());
                values[4] = difficultyLabel(question.getDifficulty());
                if (Objects.equals(question.getType(), 1) || Objects.equals(question.getType(), 2)) {
                    for (int i = 0; i < Math.min(options.size(), 6); i++) {
                        values[5 + i] = options.get(i).getOptionText();
                    }
                    values[11] = options.stream()
                            .filter(option -> Objects.equals(option.getIsCorrect(), 1))
                            .map(QuestionOption::getOptionKey)
                            .collect(Collectors.joining(","));
                } else {
                    values[11] = question.getAnswer();
                }
                values[12] = question.getAnalysis();
                values[13] = question.getTags();
                for (int i = 0; i < values.length; i++) {
                    row.createCell(i).setCellValue(values[i] == null ? "" : values[i]);
                }
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    public static String exportFileName() {
        return "questions_export_" + LocalDateTime.now(SHANGHAI).format(FILE_TIME) + ".xlsx";
    }

    /* ---------------- 解析 ---------------- */

    private WorkbookParseResult parseWorkbook(MultipartFile file) {
        List<FileErrorItem> errors = new ArrayList<>();
        List<ParsedRow> rows = new ArrayList<>();
        List<RowWarning> warnings = new ArrayList<>();
        int totalRows = 0;

        Map<String, Long> subjectIdByName = subjectMapper.selectList(
                        com.baomidou.mybatisplus.core.toolkit.Wrappers.<Subject>lambdaQuery())
                .stream().collect(Collectors.toMap(Subject::getName, Subject::getId));
        List<Stage> stages = stageMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<Stage>lambdaQuery());
        Map<String, Long> stageIdByKey = new HashMap<>();
        for (Stage stage : stages) {
            stageIdByKey.put(stage.getSubjectId() + "|" + stage.getName(), stage.getId());
        }

        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "Excel 文件没有工作表");
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();

            Map<String, Integer> headers = new HashMap<>();
            int headerRowNum = -1;
            for (int r = sheet.getFirstRowNum(); r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                boolean hasText = false;
                for (int c = 0; c < row.getLastCellNum(); c++) {
                    String text = normalizeHeader(cellText(row, c, formatter, evaluator));
                    if (!text.isEmpty()) {
                        hasText = true;
                        headers.putIfAbsent(text, c);
                    }
                }
                if (hasText) {
                    headerRowNum = r;
                    break;
                }
            }
            if (headerRowNum < 0) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "文件缺少表头行");
            }
            List<String> missing = REQUIRED_HEADERS.stream()
                    .filter(header -> !headers.containsKey(header))
                    .toList();
            if (!missing.isEmpty()) {
                throw new BusinessException(ErrorCode.PARAM_INVALID,
                        "缺少必需列：" + String.join("、", missing));
            }

            for (int r = headerRowNum + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                boolean allBlank = headers.values().stream()
                        .allMatch(index -> cellText(row, index, formatter, evaluator).isEmpty());
                if (allBlank) {
                    continue;
                }
                totalRows++;
                if (totalRows > MAX_IMPORT_ROWS) {
                    throw new BusinessException(ErrorCode.PARAM_INVALID,
                            "单次最多导入 " + MAX_IMPORT_ROWS + " 道题目，请分批导入");
                }
                parseRow(row, r + 1, headers, formatter, evaluator,
                        subjectIdByName, stageIdByKey, rows, warnings, errors);
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.FILE_INVALID, "文件无法解析，请确认是有效的 Excel 文件");
        }

        if (totalRows == 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "文件没有可导入的数据行");
        }
        return new WorkbookParseResult(rows, warnings, errors, totalRows);
    }

    private void parseRow(Row row, int rowNum, Map<String, Integer> headers,
                          DataFormatter formatter, FormulaEvaluator evaluator,
                          Map<String, Long> subjectIdByName, Map<String, Long> stageIdByKey,
                          List<ParsedRow> rows, List<RowWarning> warnings, List<FileErrorItem> errors) {
        String content = cellValue(row, headers, "题干", formatter, evaluator);
        String subjectName = cellValue(row, headers, "学科", formatter, evaluator);
        String stageName = cellValue(row, headers, "阶段", formatter, evaluator);
        String typeRaw = cellValue(row, headers, "题型", formatter, evaluator);
        String difficultyRaw = cellValue(row, headers, "难度", formatter, evaluator);
        String answerRaw = cellValue(row, headers, "正确答案", formatter, evaluator);
        String analysis = trimToNull(cellValue(row, headers, "解析", formatter, evaluator));
        String tagsRaw = cellValue(row, headers, "标签", formatter, evaluator);

        int before = errors.size();
        String trimmedContent = content.trim();
        if (trimmedContent.isEmpty()) {
            errors.add(new FileErrorItem(rowNum, "题干", "题干不能为空"));
        } else if (trimmedContent.length() > 10000) {
            errors.add(new FileErrorItem(rowNum, "题干", "题干不能超过 10000 个字符"));
        }

        Long subjectId = subjectIdByName.get(subjectName);
        if (subjectName.isEmpty()) {
            errors.add(new FileErrorItem(rowNum, "学科", "学科不能为空"));
        } else if (subjectId == null) {
            errors.add(new FileErrorItem(rowNum, "学科", "学科「" + subjectName + "」不存在"));
        }
        Long stageId = subjectId == null ? null : stageIdByKey.get(subjectId + "|" + stageName);
        if (stageName.isEmpty()) {
            errors.add(new FileErrorItem(rowNum, "阶段", "阶段不能为空"));
        } else if (subjectId != null && stageId == null) {
            errors.add(new FileErrorItem(rowNum, "阶段", "学科「" + subjectName + "」下不存在阶段「" + stageName + "」"));
        }

        Integer type = parseType(typeRaw);
        if (type == null) {
            errors.add(new FileErrorItem(rowNum, "题型", "题型只能为 单选 / 多选 / 判断 / 简答"));
        }
        Integer difficulty = parseDifficulty(difficultyRaw);
        if (difficulty == null) {
            errors.add(new FileErrorItem(rowNum, "难度", "难度只能为 简单 / 中等 / 困难"));
        }

        if (analysis != null && analysis.length() > 10000) {
            errors.add(new FileErrorItem(rowNum, "解析", "解析不能超过 10000 个字符"));
        }
        String tags = normalizeTags(tagsRaw);
        if (tags != null && tags.length() > 255) {
            errors.add(new FileErrorItem(rowNum, "标签", "标签拼接后不能超过 255 个字符"));
        }

        String answer = null;
        List<QuestionImportOption> options = new ArrayList<>();
        boolean hasOptionCells = Arrays.stream(OPTION_KEYS).anyMatch(key ->
                !cellValue(row, headers, "选项" + key, formatter, evaluator).isEmpty());

        if (type != null && (type == 1 || type == 2)) {
            List<OptionCell> optionCells = new ArrayList<>();
            for (String key : OPTION_KEYS) {
                String text = cellValue(row, headers, "选项" + key, formatter, evaluator);
                if (text.isEmpty()) {
                    continue;
                }
                if (text.length() > 500) {
                    errors.add(new FileErrorItem(rowNum, "选项" + key, "选项内容不能超过 500 个字符"));
                }
                optionCells.add(new OptionCell(key, text));
            }
            if (optionCells.size() < 2) {
                errors.add(new FileErrorItem(rowNum, "选项", "单选 / 多选题至少需要 2 个选项"));
            } else if (optionCells.size() > 6) {
                errors.add(new FileErrorItem(rowNum, "选项", "选项最多 6 项"));
            } else {
                Set<String> filledKeys = optionCells.stream().map(OptionCell::key)
                        .collect(Collectors.toCollection(TreeSet::new));
                Set<String> answerKeys = parseAnswerLetters(answerRaw);
                if (answerKeys.isEmpty()) {
                    errors.add(new FileErrorItem(rowNum, "正确答案", "请填写正确答案（A~F）"));
                } else if (!filledKeys.containsAll(answerKeys)) {
                    errors.add(new FileErrorItem(rowNum, "正确答案", "正确答案必须命中本行已填写的选项列"));
                } else if (type == 1 && answerKeys.size() != 1) {
                    errors.add(new FileErrorItem(rowNum, "正确答案", "单选题必须且只能有 1 个正确答案"));
                } else if (type == 2 && answerKeys.isEmpty()) {
                    errors.add(new FileErrorItem(rowNum, "正确答案", "多选题至少需要 1 个正确答案"));
                } else {
                    for (int index = 0; index < optionCells.size(); index++) {
                        OptionCell cell = optionCells.get(index);
                        String newKey = OPTION_KEYS[index];
                        options.add(new QuestionImportOption(newKey, cell.text(),
                                answerKeys.contains(cell.key()), index + 1));
                    }
                }
            }
        } else if (type != null && type == 3) {
            if (hasOptionCells) {
                warnings.add(new RowWarning(rowNum, "判断题的选项列将被忽略"));
            }
            answer = normalizeJudgeAnswer(answerRaw);
            if (answer == null) {
                errors.add(new FileErrorItem(rowNum, "正确答案", "判断题答案只能为 正确 / 错误"));
            }
        } else if (type != null && type == 4) {
            if (hasOptionCells) {
                warnings.add(new RowWarning(rowNum, "简答题的选项列将被忽略"));
            }
            answer = trimToNull(answerRaw);
            if (answer != null && answer.length() > 10000) {
                errors.add(new FileErrorItem(rowNum, "正确答案", "参考答案不能超过 10000 个字符"));
            }
        }

        if (errors.size() == before && stageId != null && type != null && difficulty != null) {
            rows.add(new ParsedRow(rowNum, stageId, type, difficulty, trimmedContent, answer,
                    analysis, tags, options));
        }
    }

    private Set<String> parseAnswerLetters(String raw) {
        Set<String> letters = new TreeSet<>();
        for (char c : raw.toUpperCase(Locale.ROOT).toCharArray()) {
            if (c >= 'A' && c <= 'F') {
                letters.add(String.valueOf(c));
            }
        }
        return letters;
    }

    private Integer parseType(String raw) {
        String value = raw.replace("题", "").trim();
        return switch (value) {
            case "单选" -> 1;
            case "多选" -> 2;
            case "判断" -> 3;
            case "简答" -> 4;
            default -> null;
        };
    }

    private Integer parseDifficulty(String raw) {
        return switch (raw.trim()) {
            case "简单", "易", "1" -> 1;
            case "中等", "中", "2" -> 2;
            case "困难", "难", "3" -> 3;
            default -> null;
        };
    }

    private String normalizeJudgeAnswer(String raw) {
        String value = trimToNull(raw);
        if (value == null) {
            return null;
        }
        return switch (value) {
            case "正确", "对", "是", "√", "T", "t", "true", "TRUE" -> "正确";
            case "错误", "错", "否", "×", "F", "f", "false", "FALSE" -> "错误";
            default -> null;
        };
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
        return parts.isEmpty() ? null : String.join(",", parts);
    }

    private String normalizeHeader(String raw) {
        String value = raw.replaceAll("\\s+", "").trim();
        return switch (value) {
            case "题目" -> "题干";
            case "类型" -> "题型";
            default -> value;
        };
    }

    private String cellValue(Row row, Map<String, Integer> headers, String header,
                             DataFormatter formatter, FormulaEvaluator evaluator) {
        Integer index = headers.get(header);
        return index == null ? "" : cellText(row, index, formatter, evaluator);
    }

    private String cellText(Row row, int column, DataFormatter formatter, FormulaEvaluator evaluator) {
        Cell cell = row.getCell(column);
        return cell == null ? "" : formatter.formatCellValue(cell, evaluator).trim();
    }

    private void writeRow(Row row, String[] values) {
        for (int i = 0; i < values.length; i++) {
            row.createCell(i).setCellValue(values[i] == null ? "" : values[i]);
        }
    }

    private String typeLabel(Integer type) {
        if (type == null) {
            return "";
        }
        return switch (type) {
            case 1 -> "单选";
            case 2 -> "多选";
            case 3 -> "判断";
            case 4 -> "简答";
            default -> "";
        };
    }

    private String difficultyLabel(Integer difficulty) {
        if (difficulty == null) {
            return "";
        }
        return switch (difficulty) {
            case 1 -> "简单";
            case 2 -> "中等";
            case 3 -> "困难";
            default -> "";
        };
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.FILE_INVALID, "请选择要导入的 Excel 文件");
        }
        String filename = file.getOriginalFilename();
        String lower = filename == null ? "" : filename.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".xlsx") && !lower.endsWith(".xls")) {
            throw new BusinessException(ErrorCode.FILE_INVALID, "仅支持 .xlsx / .xls 格式的 Excel 文件");
        }
        if (file.getSize() > MAX_FILE_SIZE) {
            throw new BusinessException(ErrorCode.FILE_INVALID, "文件大小不能超过 5MB");
        }
    }

    private String previewKey(String token) {
        Long adminId = SecurityUtils.requireUser().id();
        return PREVIEW_PREFIX + adminId + ":" + token;
    }

    private void cachePreview(String token, QuestionImportPayload payload) {
        try {
            redis.opsForValue().set(previewKey(token),
                    objectMapper.writeValueAsString(payload), PREVIEW_TTL);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    private void publishImportLog(String fileName, int total) {
        String targetName = String.format("批量导入《%s》：成功 %d 道",
                fileName == null ? "导入文件" : fileName, total);
        if (targetName.length() > 250) {
            targetName = targetName.substring(0, 250);
        }
        String finalTargetName = targetName;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    operationLogPublisher.publishCurrent("其他", "题目", finalTargetName);
                }
            });
        } else {
            operationLogPublisher.publishCurrent("其他", "题目", finalTargetName);
        }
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

    private record OptionCell(String key, String text) {
    }

    private record ParsedRow(
            int row,
            Long stageId,
            int type,
            int difficulty,
            String content,
            String answer,
            String analysis,
            String tags,
            List<QuestionImportOption> options
    ) {
    }

    private record RowWarning(int row, String reason) {
    }

    private record WorkbookParseResult(
            List<ParsedRow> rows,
            List<RowWarning> warnings,
            List<FileErrorItem> errors,
            int totalRows
    ) {
    }
}

package com.yunshu.zhixue.modules.interviewbank.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.FileErrorItem;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportParsedRow;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportPayload;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportPreviewResponse;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportResult;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportRowPreview;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportSubjectCount;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewImportWarning;
import com.yunshu.zhixue.modules.interviewbank.entity.InterviewQuestion;
import com.yunshu.zhixue.modules.interviewbank.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import com.yunshu.zhixue.modules.system.service.OperationLogPublisher;
import com.yunshu.zhixue.security.SecurityUtils;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.CellValue;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.FormulaEvaluator;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** 面试题库 Excel 导入与模板（A-I07 / A-I08 / A-I15）。 */
@Service
public class InterviewQuestionImportService {

    private static final String PREVIEW_PREFIX = "interview:import:preview:";
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);
    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 500;
    private static final int WARNING_LIMIT = 200;
    private static final int PREVIEW_ROW_LIMIT = 200;
    private static final int SOURCE_IMPORT = 3;
    private static final int STATUS_PUBLISHED = 1;
    private static final int DEFAULT_DIFFICULTY = 2;
    private static final int COLUMN_NAME_MAX = 255;

    private static final String[] HEADERS = {
            "所属学科", "题干", "难度", "主题", "标签", "参考答案"
    };
    private static final List<String> REQUIRED_HEADERS = List.of("所属学科", "题干");

    private final InterviewQuestionMapper interviewQuestionMapper;
    private final SubjectMapper subjectMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final OperationLogPublisher operationLogPublisher;

    public InterviewQuestionImportService(InterviewQuestionMapper interviewQuestionMapper,
                                          SubjectMapper subjectMapper,
                                          StringRedisTemplate redis,
                                          ObjectMapper objectMapper,
                                          OperationLogPublisher operationLogPublisher) {
        this.interviewQuestionMapper = interviewQuestionMapper;
        this.subjectMapper = subjectMapper;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.operationLogPublisher = operationLogPublisher;
    }

    /* ---------------- A-I07 导入预览 ---------------- */

    public InterviewImportPreviewResponse preview(MultipartFile file) {
        validateFile(file);
        WorkbookParseResult parseResult = parseWorkbook(file);
        if (!parseResult.errors().isEmpty()) {
            throw new BusinessException(ErrorCode.IMPORT_INVALID,
                    "导入文件校验未通过（共 " + parseResult.errors().size() + " 处问题），请修正后重新上传",
                    null, parseResult.errors());
        }

        String fileName = displayFileName(file);
        List<InterviewImportParsedRow> payloadRows = parseResult.rows().stream()
                .map(row -> new InterviewImportParsedRow(row.seq(), row.row(), row.subjectId(),
                        row.subjectName(), row.content(), row.referenceAnswer(), row.topic(),
                        row.difficulty(), row.tags()))
                .toList();
        String token = UUID.randomUUID().toString().replace("-", "");
        InterviewImportPayload payload = new InterviewImportPayload(fileName, payloadRows);
        cachePreview(token, payload);

        Map<Long, InterviewImportSubjectCount> summary = new LinkedHashMap<>();
        for (InterviewImportParsedRow row : payloadRows) {
            InterviewImportSubjectCount current = summary.get(row.subjectId());
            summary.put(row.subjectId(), current == null
                    ? new InterviewImportSubjectCount(row.subjectId(), row.subjectName(), 1)
                    : new InterviewImportSubjectCount(row.subjectId(), row.subjectName(),
                            current.count() + 1));
        }
        List<InterviewImportWarning> warnings = parseResult.warnings().stream()
                .limit(WARNING_LIMIT)
                .map(warning -> new InterviewImportWarning(warning.row(), warning.reason()))
                .toList();
        List<InterviewImportRowPreview> rows = payloadRows.stream()
                .limit(PREVIEW_ROW_LIMIT)
                .map(row -> new InterviewImportRowPreview(row.row(), row.subjectName(), row.content(),
                        row.topic(), row.difficulty(), row.tags()))
                .toList();
        return new InterviewImportPreviewResponse(
                fileName,
                file.getSize(),
                parseResult.rows().size(),
                new ArrayList<>(summary.values()),
                parseResult.warnings().size(),
                warnings,
                rows,
                token);
    }

    /* ---------------- A-I08 导入确认 ---------------- */

    @Transactional
    public InterviewImportResult confirm(String previewToken) {
        String key = previewKey(previewToken.trim());
        String json = redis.opsForValue().getAndDelete(key);
        if (json == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预览已失效，请重新上传文件");
        }
        InterviewImportPayload payload;
        try {
            payload = objectMapper.readValue(json, InterviewImportPayload.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预览已失效，请重新上传文件");
        }

        Set<Long> subjectIds = payload.rows().stream()
                .map(InterviewImportParsedRow::subjectId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (!subjectIds.isEmpty()
                && subjectMapper.selectBatchIds(subjectIds).size() != subjectIds.size()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "学科信息已变更，请重新上传预览");
        }

        LocalDateTime now = nowUtc();
        String sourceDocName = truncate(payload.fileName(), COLUMN_NAME_MAX);
        for (InterviewImportParsedRow row : payload.rows()) {
            InterviewQuestion question = new InterviewQuestion();
            question.setSubjectId(row.subjectId());
            question.setContent(row.content());
            question.setReferenceAnswer(row.referenceAnswer());
            question.setTopic(row.topic());
            question.setDifficulty(row.difficulty());
            question.setTags(row.tags());
            question.setSourceType(SOURCE_IMPORT);
            question.setSourceDocName(sourceDocName);
            question.setSourceSeq(row.seq());
            question.setStatus(STATUS_PUBLISHED);
            question.setCreatedAt(now);
            question.setUpdatedAt(now);
            interviewQuestionMapper.insert(question);
        }

        publishImportLog(sourceDocName, payload.rows().size());
        return new InterviewImportResult(payload.rows().size());
    }

    /* ---------------- A-I15 导入模板 ---------------- */

    public byte[] buildTemplate() {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("面试题数据");
            Row header = sheet.createRow(0);
            for (int i = 0; i < HEADERS.length; i++) {
                header.createCell(i).setCellValue(HEADERS[i]);
                sheet.setColumnWidth(i, (i == 1 ? 50 : i == 5 ? 60 : 20) * 256);
            }
            writeRow(sheet.createRow(1), new String[]{
                    "AI应用与智能体开发",
                    "请说明 Ollama 本地部署大模型的主要流程。",
                    "中等",
                    "大模型与本地部署",
                    "Ollama,本地部署",
                    "1. 安装 Ollama 并拉取所需模型。\n2. 配置推理服务并开放 HTTP 接口。\n3. 结合业务系统调用并监控资源占用。"
            });
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    /* ---------------- 解析 ---------------- */

    private WorkbookParseResult parseWorkbook(MultipartFile file) {
        List<FileErrorItem> errors = new ArrayList<>();
        List<ParsedRow> rows = new ArrayList<>();
        List<RowWarning> warnings = new ArrayList<>();
        int totalRows = 0;

        Map<String, Long> subjectIdByName = new HashMap<>();
        for (Subject subject : subjectMapper.selectList(
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<Subject>lambdaQuery())) {
            if (subject.getName() != null) {
                subjectIdByName.putIfAbsent(subject.getName().trim(), subject.getId());
            }
        }

        try (Workbook workbook = WorkbookFactory.create(file.getInputStream())) {
            if (workbook.getNumberOfSheets() == 0) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "Excel 文件没有工作表");
            }
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            FormulaEvaluator evaluator = workbook.getCreationHelper().createFormulaEvaluator();

            HeaderRow headerRow = findHeaderRow(sheet, formatter, evaluator);
            if (headerRow == null) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "文件缺少表头行");
            }
            Map<String, Integer> headers = headerRow.headers();
            List<String> missing = REQUIRED_HEADERS.stream()
                    .filter(header -> !headers.containsKey(header))
                    .toList();
            if (!missing.isEmpty()) {
                throw new BusinessException(ErrorCode.PARAM_INVALID,
                        "缺少必需列：" + String.join("、", missing));
            }

            for (int r = headerRow.rowNum() + 1; r <= sheet.getLastRowNum(); r++) {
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
                            "单次最多导入 " + MAX_IMPORT_ROWS + " 道面试题，请分批导入");
                }
                parseRow(row, r + 1, totalRows, headers, formatter, evaluator,
                        subjectIdByName, rows, warnings, errors);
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

    private void parseRow(Row row, int rowNum, int dataSeq, Map<String, Integer> headers,
                          DataFormatter formatter, FormulaEvaluator evaluator,
                          Map<String, Long> subjectIdByName,
                          List<ParsedRow> rows, List<RowWarning> warnings,
                          List<FileErrorItem> errors) {
        String subjectName = cellValue(row, headers, "所属学科", formatter, evaluator).trim();
        String content = cellValue(row, headers, "题干", formatter, evaluator).trim();
        String difficultyRaw = cellValue(row, headers, "难度", formatter, evaluator).trim();
        String topicRaw = cellValue(row, headers, "主题", formatter, evaluator);
        String tagsRaw = cellValue(row, headers, "标签", formatter, evaluator);
        String referenceAnswerRaw = cellValue(row, headers, "参考答案", formatter, evaluator);

        int before = errors.size();

        if (content.isEmpty()) {
            errors.add(new FileErrorItem(rowNum, "题干", "题干不能为空"));
        } else if (content.length() > 2000) {
            errors.add(new FileErrorItem(rowNum, "题干", "题干不能超过 2000 个字符"));
        }

        Long subjectId = subjectIdByName.get(subjectName);
        if (subjectName.isEmpty()) {
            errors.add(new FileErrorItem(rowNum, "所属学科", "所属学科不能为空"));
        } else if (subjectId == null) {
            errors.add(new FileErrorItem(rowNum, "所属学科",
                    "学科「" + subjectName + "」不存在（不会自动创建学科）"));
        }

        Integer difficulty;
        if (difficultyRaw.isEmpty()) {
            difficulty = DEFAULT_DIFFICULTY;
            warnings.add(new RowWarning(rowNum, "难度未填写，已按「中等」处理"));
        } else {
            difficulty = parseDifficulty(difficultyRaw);
            if (difficulty == null) {
                errors.add(new FileErrorItem(rowNum, "难度",
                        "难度只能为 简单 / 中等 / 困难（或 1 / 2 / 3）"));
            }
        }

        String topic = trimToNull(topicRaw);
        if (topic != null && topic.length() > 50) {
            errors.add(new FileErrorItem(rowNum, "主题", "主题不能超过 50 个字符"));
        }

        String tags = normalizeTags(tagsRaw);
        if (tags != null && tags.length() > 255) {
            errors.add(new FileErrorItem(rowNum, "标签", "标签拼接后不能超过 255 个字符"));
        }

        String referenceAnswer = trimToNull(referenceAnswerRaw);
        if (referenceAnswer != null && referenceAnswer.length() > 10000) {
            errors.add(new FileErrorItem(rowNum, "参考答案", "参考答案不能超过 10000 个字符"));
        }

        if (errors.size() == before && subjectId != null && difficulty != null) {
            rows.add(new ParsedRow(dataSeq, rowNum, subjectId, subjectName, content,
                    referenceAnswer, topic, difficulty, tags));
        }
    }

    private HeaderRow findHeaderRow(Sheet sheet, DataFormatter formatter, FormulaEvaluator evaluator) {
        HeaderRow fallback = null;
        for (int r = sheet.getFirstRowNum(); r <= sheet.getLastRowNum(); r++) {
            Row row = sheet.getRow(r);
            if (row == null) {
                continue;
            }
            Map<String, Integer> headers = new LinkedHashMap<>();
            boolean hasText = false;
            for (int c = 0; c < row.getLastCellNum(); c++) {
                String text = normalizeHeader(cellText(row, c, formatter, evaluator));
                if (!text.isEmpty()) {
                    hasText = true;
                    headers.putIfAbsent(text, c);
                }
            }
            if (!hasText) {
                continue;
            }
            if (fallback == null) {
                fallback = new HeaderRow(r, headers);
            }
            if (headers.containsKey("所属学科") && headers.containsKey("题干")) {
                return new HeaderRow(r, headers);
            }
        }
        return fallback;
    }

    private Integer parseDifficulty(String raw) {
        String value = raw.trim();
        return switch (value) {
            case "简单", "易", "1" -> 1;
            case "中等", "中", "2" -> 2;
            case "困难", "难", "3" -> 3;
            default -> null;
        };
    }

    private String normalizeHeader(String raw) {
        String value = raw.replaceAll("\\s+", "").trim();
        return switch (value) {
            case "方向" -> "所属学科";
            case "题目" -> "题干";
            case "知识点" -> "主题";
            default -> value;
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

    private String cellValue(Row row, Map<String, Integer> headers, String header,
                             DataFormatter formatter, FormulaEvaluator evaluator) {
        Integer index = headers.get(header);
        return index == null ? "" : cellText(row, index, formatter, evaluator);
    }

    private String cellText(Row row, int column, DataFormatter formatter, FormulaEvaluator evaluator) {
        Cell cell = row.getCell(column);
        if (cell == null) {
            return "";
        }
        if (cell.getCellType() == CellType.FORMULA) {
            try {
                CellValue value = evaluator.evaluate(cell);
                if (value != null && value.getCellType() != CellType.ERROR) {
                    return formatter.formatCellValue(cell, evaluator).trim();
                }
            } catch (RuntimeException ex) {
                // 文本被 Excel 误识别为公式（如「=与equals区别」）时求值会失败，按公式原文兜底
            }
            return ("=" + cell.getCellFormula()).trim();
        }
        return formatter.formatCellValue(cell, evaluator).trim();
    }

    private void writeRow(Row row, String[] values) {
        for (int i = 0; i < values.length; i++) {
            row.createCell(i).setCellValue(values[i] == null ? "" : values[i]);
        }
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

    private String displayFileName(MultipartFile file) {
        String name = trimToNull(file.getOriginalFilename());
        return name == null ? "导入文件" : name;
    }

    private String previewKey(String token) {
        Long adminId = SecurityUtils.requireUser().id();
        return PREVIEW_PREFIX + adminId + ":" + token;
    }

    private void cachePreview(String token, InterviewImportPayload payload) {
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
                    operationLogPublisher.publishCurrent("其他", "面试题", finalTargetName);
                }
            });
        } else {
            operationLogPublisher.publishCurrent("其他", "面试题", finalTargetName);
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        return value.length() > maxLength ? value.substring(0, maxLength) : value;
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

    private record HeaderRow(int rowNum, Map<String, Integer> headers) {
    }

    private record ParsedRow(
            int seq,
            int row,
            Long subjectId,
            String subjectName,
            String content,
            String referenceAnswer,
            String topic,
            int difficulty,
            String tags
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

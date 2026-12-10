package com.yunshu.zhixue.modules.course.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.FileErrorItem;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.course.dto.CourseImportParsedRow;
import com.yunshu.zhixue.modules.course.dto.CourseImportPayload;
import com.yunshu.zhixue.modules.course.dto.CourseImportPreviewResponse;
import com.yunshu.zhixue.modules.course.dto.CourseImportResult;
import com.yunshu.zhixue.modules.course.dto.CourseImportRow;
import com.yunshu.zhixue.modules.course.dto.CourseImportWarning;
import com.yunshu.zhixue.modules.course.dto.CourseMatchRow;
import com.yunshu.zhixue.modules.course.dto.CourseResponse;
import com.yunshu.zhixue.modules.course.dto.CourseSaveRequest;
import com.yunshu.zhixue.modules.course.dto.CourseStatsResponse;
import com.yunshu.zhixue.modules.course.dto.CourseSubjectItem;
import com.yunshu.zhixue.modules.course.dto.CourseSubjectNameRow;
import com.yunshu.zhixue.modules.course.dto.CourseSubjectOption;
import com.yunshu.zhixue.modules.course.entity.Course;
import com.yunshu.zhixue.modules.course.entity.CourseSubject;
import com.yunshu.zhixue.modules.course.mapper.CourseMapper;
import com.yunshu.zhixue.modules.course.mapper.CourseSubjectMapper;
import com.yunshu.zhixue.modules.subject.entity.Subject;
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
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/** B 站课程库（A-C01~A-C08）。 */
@Service
public class CourseService {

    private static final String PREVIEW_PREFIX = "course:import:preview:";
    private static final Duration PREVIEW_TTL = Duration.ofMinutes(30);
    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private static final int MAX_IMPORT_ROWS = 2000;
    private static final int PREVIEW_ROW_LIMIT = 200;
    private static final String[] TEMPLATE_HEADERS =
            {"课程名称", "所属学科", "来源", "时长（分钟）", "BV号", "封面", "播放链接"};
    private static final List<String> REQUIRED_HEADERS = List.of("课程名称", "时长（分钟）");
    private static final String STATUS_NEW = "NEW";
    private static final String STATUS_UPDATE = "UPDATE";
    private static final String STATUS_WARNING = "WARNING";
    private static final String OTHER_SUBJECT_LABEL = "其他学科";

    private final CourseMapper courseMapper;
    private final CourseSubjectMapper courseSubjectMapper;
    private final SubjectMapper subjectMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final OperationLogPublisher operationLogPublisher;

    public CourseService(CourseMapper courseMapper,
                         CourseSubjectMapper courseSubjectMapper,
                         SubjectMapper subjectMapper,
                         StringRedisTemplate redis,
                         ObjectMapper objectMapper,
                         OperationLogPublisher operationLogPublisher) {
        this.courseMapper = courseMapper;
        this.courseSubjectMapper = courseSubjectMapper;
        this.subjectMapper = subjectMapper;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.operationLogPublisher = operationLogPublisher;
    }

    /* ---------------- A-C01 统计卡 ---------------- */

    public CourseStatsResponse stats() {
        List<CourseSubjectOption> subjects = activeSubjects().stream()
                .map(subject -> new CourseSubjectOption(subject.getId(), subject.getName()))
                .toList();
        return new CourseStatsResponse(
                courseMapper.countCourses(),
                courseMapper.sumDurationMinutes(),
                courseMapper.countRelatedSubjects(),
                subjects);
    }

    /* ---------------- A-C02 列表 ---------------- */

    public PageResult<CourseResponse> list(String keyword, Long subjectId, Integer source,
                                           int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);

        LambdaQueryWrapper<Course> wrapper = Wrappers.lambdaQuery();
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(Course::getName, kw).or().like(Course::getBvid, kw));
        }
        if (source != null) {
            wrapper.eq(Course::getSource, source);
        }
        if (subjectId != null) {
            if (subjectId == 0) {
                wrapper.isNull(Course::getSubjectId);
            } else {
                // 宽口径：主学科命中或 course_subject 关联命中（与学科卡片课程数一致）
                wrapper.and(w -> w.eq(Course::getSubjectId, subjectId)
                        .or()
                        .exists("""
                                SELECT 1 FROM course_subject cs
                                 WHERE cs.course_id = course.id
                                   AND cs.subject_id = {0}
                                   AND cs.delete_flag = 0
                                """, subjectId));
            }
        }
        // 导入批次按 Excel 行序在前，非导入课程（sort_order 为空）在后、最新在前
        wrapper.last("ORDER BY (sort_order IS NULL) ASC, sort_order ASC, id DESC");

        Page<Course> result = courseMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<Course> courses = result.getRecords();
        if (courses.isEmpty()) {
            return new PageResult<>(List.of(), result.getTotal(), safePage, safeSize);
        }

        List<Long> courseIds = courses.stream().map(Course::getId).toList();
        Map<Long, List<CourseSubjectNameRow>> linksByCourse = courseSubjectMapper
                .selectNamesByCourseIds(courseIds).stream()
                .collect(Collectors.groupingBy(CourseSubjectNameRow::getCourseId));

        Set<Long> subjectIds = new HashSet<>();
        courses.stream().map(Course::getSubjectId).filter(Objects::nonNull).forEach(subjectIds::add);
        linksByCourse.values().forEach(links -> links.forEach(link -> subjectIds.add(link.getSubjectId())));
        Map<Long, Subject> subjectById = subjectIds.isEmpty()
                ? Map.of()
                : subjectMapper.selectBatchIds(subjectIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Function.identity()));

        List<CourseResponse> list = courses.stream()
                .map(course -> toResponse(course, linksByCourse.get(course.getId()), subjectById))
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    /* ---------------- A-C03 新增 ---------------- */

    @Transactional
    public CourseResponse create(CourseSaveRequest request) {
        SubjectAssignment assignment = resolveSubjects(request.subjectIds(), false);
        String name = request.name().trim();
        String bvid = trimToNull(request.bvid());
        String coverUrl = trimToNull(request.coverUrl());
        String link = trimToNull(request.link());
        if (link == null && bvid != null) {
            link = bilibiliUrl(bvid);
        }
        ensureBvidAvailable(bvid, null);

        LocalDateTime now = nowUtc();
        Course course = new Course();
        course.setName(name);
        course.setCoverUrl(coverUrl);
        course.setDurationMinutes(request.durationMinutes());
        course.setSource(request.source() == null ? 1 : request.source());
        course.setLink(link);
        course.setBvid(bvid);
        course.setSubjectId(assignment.primarySubjectId());
        course.setSortOrder(null);
        course.setCreatedAt(now);
        course.setUpdatedAt(now);
        try {
            courseMapper.insert(course);
        } catch (DuplicateKeyException ex) {
            throw bvidTaken();
        }
        replaceCourseSubjects(course.getId(), assignment.extraSubjectIds());
        return loadResponse(course.getId());
    }

    /* ---------------- A-C04 编辑 ---------------- */

    @Transactional
    public void update(Long id, CourseSaveRequest request) {
        requireCourse(id);
        SubjectAssignment assignment = resolveSubjects(request.subjectIds(), true);
        String name = request.name().trim();
        String bvid = trimToNull(request.bvid());
        String coverUrl = trimToNull(request.coverUrl());
        String link = trimToNull(request.link());
        if (link == null && bvid != null) {
            link = bilibiliUrl(bvid);
        }
        ensureBvidAvailable(bvid, id);

        LambdaUpdateWrapper<Course> update = Wrappers.<Course>lambdaUpdate()
                .eq(Course::getId, id)
                .set(Course::getName, name)
                .set(Course::getCoverUrl, coverUrl)
                .set(Course::getDurationMinutes, request.durationMinutes())
                .set(Course::getSource, request.source() == null ? 1 : request.source())
                .set(Course::getLink, link)
                .set(Course::getBvid, bvid)
                .set(Course::getUpdatedAt, nowUtc());
        if (assignment != null) {
            update.set(Course::getSubjectId, assignment.primarySubjectId());
        }
        try {
            courseMapper.update(null, update);
        } catch (DuplicateKeyException ex) {
            throw bvidTaken();
        }
        if (assignment != null) {
            replaceCourseSubjects(id, assignment.extraSubjectIds());
        }
    }

    /* ---------------- A-C05 删除 ---------------- */

    @Transactional
    public void delete(Long id) {
        requireCourse(id);
        long referencedRoutes = courseMapper.countRouteReferences(id);
        if (referencedRoutes > 0) {
            throw new BusinessException(ErrorCode.REFERENCED_RESOURCE,
                    String.format("该课程已被 %d 条学习路线引用，请先从路线中移除", referencedRoutes));
        }
        courseSubjectMapper.delete(Wrappers.<CourseSubject>lambdaQuery()
                .eq(CourseSubject::getCourseId, id));
        courseMapper.deleteById(id);
    }

    /* ---------------- A-C06 导入预览 ---------------- */

    public CourseImportPreviewResponse previewImport(MultipartFile file) {
        validateImportFile(file);
        List<RowWork> works = parseWorkbook(file);

        Map<String, Long> subjectIdByName = new HashMap<>();
        Map<Long, String> subjectNameById = new HashMap<>();
        activeSubjects().forEach(subject -> {
            subjectIdByName.put(subject.getName(), subject.getId());
            subjectNameById.put(subject.getId(), subject.getName());
        });
        resolveSubjectsForRows(works, subjectIdByName, subjectNameById);

        List<FileErrorItem> errors = new ArrayList<>();
        markDuplicateBvids(works);
        matchExistingCourses(works, errors);
        if (!errors.isEmpty()) {
            throw new BusinessException(ErrorCode.IMPORT_INVALID,
                    "导入文件校验未通过（共 " + errors.size() + " 处问题），请修正后重新上传",
                    null, errors);
        }

        List<CourseImportParsedRow> payloadRows = new ArrayList<>();
        List<CourseImportRow> previewRows = new ArrayList<>();
        List<CourseImportWarning> warnings = new ArrayList<>();
        int createCount = 0;
        int updateCount = 0;
        int warningCount = 0;
        for (RowWork work : works) {
            String status;
            if (!work.warnings.isEmpty()) {
                status = STATUS_WARNING;
                warningCount++;
            } else if (work.existingCourseId != null) {
                status = STATUS_UPDATE;
                updateCount++;
            } else {
                status = STATUS_NEW;
                createCount++;
            }
            String reason = work.warnings.isEmpty() ? null : String.join("；", work.warnings);
            if (reason != null && warnings.size() < PREVIEW_ROW_LIMIT) {
                warnings.add(new CourseImportWarning(work.row, reason));
            }
            if (previewRows.size() < PREVIEW_ROW_LIMIT) {
                previewRows.add(new CourseImportRow(
                        work.row,
                        work.name,
                        work.durationMinutes,
                        work.subjectNames.isEmpty() ? List.of(OTHER_SUBJECT_LABEL) : work.subjectNames,
                        status,
                        reason));
            }
            if (!work.skip) {
                payloadRows.add(new CourseImportParsedRow(
                        work.row, work.name, work.coverUrl, work.durationMinutes, work.source,
                        work.link, work.bvid, work.primarySubjectId, work.extraSubjectIds,
                        work.existingCourseId));
            }
        }

        List<Long> existingIds = payloadRows.stream()
                .map(CourseImportParsedRow::existingCourseId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        long referencedCourses = existingIds.isEmpty() ? 0 : courseMapper.countReferencedCourses(existingIds);
        long referencedRoutes = existingIds.isEmpty() ? 0 : courseMapper.countReferencedRoutes(existingIds);

        String previewToken = UUID.randomUUID().toString().replace("-", "");
        int batchBase = courseMapper.selectMaxSortOrder();
        CourseImportPayload payload = new CourseImportPayload(file.getOriginalFilename(), batchBase, payloadRows);
        cachePreview(previewToken, payload);

        return new CourseImportPreviewResponse(
                file.getOriginalFilename(),
                file.getSize(),
                works.size(),
                createCount,
                updateCount,
                warningCount,
                warnings,
                previewRows,
                referencedCourses,
                referencedRoutes,
                previewToken);
    }

    /* ---------------- A-C07 导入确认 ---------------- */

    @Transactional
    public CourseImportResult confirmImport(String previewToken) {
        String key = previewKey(previewToken.trim());
        String json = redis.opsForValue().getAndDelete(key);
        if (json == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预览已失效，请重新上传文件");
        }
        CourseImportPayload payload;
        try {
            payload = objectMapper.readValue(json, CourseImportPayload.class);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "预览已失效，请重新上传文件");
        }

        Set<Long> subjectIds = new HashSet<>();
        payload.rows().forEach(row -> {
            if (row.primarySubjectId() != null) {
                subjectIds.add(row.primarySubjectId());
            }
            subjectIds.addAll(row.extraSubjectIds());
        });
        if (!subjectIds.isEmpty() && subjectMapper.selectBatchIds(subjectIds).size() != subjectIds.size()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "学科信息已变更，请重新上传预览");
        }

        int created = 0;
        int updated = 0;
        LocalDateTime now = nowUtc();
        for (CourseImportParsedRow row : payload.rows()) {
            int sortOrder = payload.batchBase() + row.row();
            Course existing = row.existingCourseId() == null ? null : courseMapper.selectById(row.existingCourseId());
            Long courseId;
            if (existing != null) {
                LambdaUpdateWrapper<Course> update = Wrappers.<Course>lambdaUpdate()
                        .eq(Course::getId, existing.getId())
                        .set(Course::getName, row.name())
                        .set(Course::getCoverUrl, row.coverUrl())
                        .set(Course::getDurationMinutes, row.durationMinutes())
                        .set(Course::getSource, row.source())
                        .set(Course::getLink, row.link())
                        .set(Course::getBvid, row.bvid())
                        .set(Course::getSubjectId, row.primarySubjectId())
                        .set(Course::getSortOrder, sortOrder)
                        .set(Course::getUpdatedAt, now);
                try {
                    courseMapper.update(null, update);
                } catch (DuplicateKeyException ex) {
                    throw new BusinessException(ErrorCode.IMPORT_INVALID,
                            "第 " + row.row() + " 行 BV 号与库中课程冲突，请重新预览");
                }
                courseId = existing.getId();
                updated++;
            } else {
                Course course = new Course();
                course.setName(row.name());
                course.setCoverUrl(row.coverUrl());
                course.setDurationMinutes(row.durationMinutes());
                course.setSource(row.source());
                course.setLink(row.link());
                course.setBvid(row.bvid());
                course.setSubjectId(row.primarySubjectId());
                course.setSortOrder(sortOrder);
                course.setCreatedAt(now);
                course.setUpdatedAt(now);
                try {
                    courseMapper.insert(course);
                } catch (DuplicateKeyException ex) {
                    throw new BusinessException(ErrorCode.IMPORT_INVALID,
                            "第 " + row.row() + " 行 BV 号与库中课程冲突，请重新预览");
                }
                courseId = course.getId();
                created++;
            }
            replaceCourseSubjects(courseId, row.extraSubjectIds());
        }

        publishImportLog(payload.fileName(), created, updated);
        return new CourseImportResult(created, updated, created + updated);
    }

    /* ---------------- A-C08 导入模板 ---------------- */

    public byte[] buildTemplate() {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("课程导入");
            Row header = sheet.createRow(0);
            for (int i = 0; i < TEMPLATE_HEADERS.length; i++) {
                header.createCell(i).setCellValue(TEMPLATE_HEADERS[i]);
                sheet.setColumnWidth(i, 22 * 256);
            }
            writeTemplateRow(sheet.createRow(1),
                    "智能体开发实战", "AI应用与智能体开发", "B站", "320", "BV1xx411c7mD", "", "");
            writeTemplateRow(sheet.createRow(2),
                    "大模型原理与微调", "AI大模型开发", "B站", "420", "BV1ef4y1z7Wq", "", "");
            workbook.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    /* ---------------- 解析与校验 ---------------- */

    private void validateImportFile(MultipartFile file) {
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

    private List<RowWork> parseWorkbook(MultipartFile file) {
        List<FileErrorItem> errors = new ArrayList<>();
        List<RowWork> works = new ArrayList<>();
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
                    String text = cellText(row, c, formatter, evaluator);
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
            List<String> missing = REQUIRED_HEADERS.stream().filter(h -> !headers.containsKey(h)).toList();
            if (!missing.isEmpty()) {
                throw new BusinessException(ErrorCode.PARAM_INVALID,
                        "缺少必需列：" + String.join("、", missing));
            }

            for (int r = headerRowNum + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) {
                    continue;
                }
                RowWork work = parseRow(row, r + 1, headers, formatter, evaluator, errors);
                if (work != null) {
                    works.add(work);
                }
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (Exception ex) {
            throw new BusinessException(ErrorCode.FILE_INVALID, "文件无法解析，请确认是有效的 Excel 文件");
        }

        if (works.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "文件没有可导入的数据行");
        }
        if (works.size() > MAX_IMPORT_ROWS) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "单次最多导入 2000 行，请分批导入");
        }
        if (!errors.isEmpty()) {
            throw new BusinessException(ErrorCode.IMPORT_INVALID,
                    "导入文件校验未通过（共 " + errors.size() + " 处问题），请修正后重新上传",
                    null, errors);
        }
        return works;
    }

    /** 解析单行；整行空值时返回 null 跳过。 */
    private RowWork parseRow(Row row, int rowNum, Map<String, Integer> headers,
                             DataFormatter formatter, FormulaEvaluator evaluator,
                             List<FileErrorItem> errors) {
        String name = cellValue(row, headers, "课程名称", formatter, evaluator);
        String subjectRaw = cellValue(row, headers, "所属学科", formatter, evaluator);
        String sourceRaw = cellValue(row, headers, "来源", formatter, evaluator);
        String durationRaw = cellValue(row, headers, "时长（分钟）", formatter, evaluator);
        String bvid = trimToNull(cellValue(row, headers, "BV号", formatter, evaluator));
        String coverUrl = trimToNull(cellValue(row, headers, "封面", formatter, evaluator));
        String link = trimToNull(cellValue(row, headers, "播放链接", formatter, evaluator));

        if (name.isEmpty() && subjectRaw.isEmpty() && sourceRaw.isEmpty() && durationRaw.isEmpty()
                && bvid == null && coverUrl == null && link == null) {
            return null;
        }

        RowWork work = new RowWork();
        work.row = rowNum;
        work.name = name;
        work.bvid = bvid;
        work.coverUrl = coverUrl;
        work.link = link;
        if (subjectRaw != null && !subjectRaw.isEmpty()) {
            work.subjectRaw = subjectRaw;
        }

        if (name.isEmpty()) {
            errors.add(new FileErrorItem(rowNum, "课程名称", "课程名称不能为空"));
        } else if (name.length() > 100) {
            errors.add(new FileErrorItem(rowNum, "课程名称", "课程名称不能超过 100 个字符"));
        }
        if (durationRaw.isEmpty()) {
            errors.add(new FileErrorItem(rowNum, "时长（分钟）", "时长不能为空"));
        } else {
            Integer minutes = parseMinutes(durationRaw);
            if (minutes == null) {
                errors.add(new FileErrorItem(rowNum, "时长（分钟）", "时长必须为 0~1000000 的整数分钟"));
            } else {
                work.durationMinutes = minutes;
            }
        }
        if (!sourceRaw.isEmpty()) {
            Integer source = parseSource(sourceRaw);
            if (source == null) {
                errors.add(new FileErrorItem(rowNum, "来源", "来源只能为「B站」或「其他」"));
            } else {
                work.source = source;
            }
        }
        if (bvid != null && bvid.length() > 20) {
            errors.add(new FileErrorItem(rowNum, "BV号", "BV 号不能超过 20 个字符"));
        }
        if (coverUrl != null && coverUrl.length() > 500) {
            errors.add(new FileErrorItem(rowNum, "封面", "封面 URL 不能超过 500 个字符"));
        }
        if (link != null && link.length() > 500) {
            errors.add(new FileErrorItem(rowNum, "播放链接", "播放链接不能超过 500 个字符"));
        }
        return work;
    }

    private void resolveSubjectsForRows(List<RowWork> works,
                                        Map<String, Long> subjectIdByName,
                                        Map<Long, String> subjectNameById) {
        for (RowWork work : works) {
            if (work.subjectRaw == null) {
                continue;
            }
            for (String part : work.subjectRaw.split("[,，]")) {
                String subjectName = part.trim();
                if (subjectName.isEmpty()) {
                    continue;
                }
                Long subjectId = subjectIdByName.get(subjectName);
                if (subjectId == null) {
                    work.warnings.add("学科「" + subjectName + "」不存在，已归入其他学科");
                    continue;
                }
                if (!work.subjectNames.contains(subjectNameById.get(subjectId))) {
                    work.subjectNames.add(subjectNameById.get(subjectId));
                    if (work.primarySubjectId == null) {
                        work.primarySubjectId = subjectId;
                    } else if (!work.extraSubjectIds.contains(subjectId)) {
                        work.extraSubjectIds.add(subjectId);
                    }
                }
            }
        }
    }

    /** 同一文件内 BV 号重复：后行覆盖前行，前行标记警告且不重复入库。 */
    private void markDuplicateBvids(List<RowWork> works) {
        Map<String, RowWork> seen = new HashMap<>();
        for (RowWork work : works) {
            if (work.bvid == null) {
                continue;
            }
            RowWork previous = seen.put(work.bvid, work);
            if (previous != null) {
                previous.skip = true;
                previous.warnings.add("BV 号与第 " + work.row + " 行重复，以该行为准（本行不重复入库）");
            }
        }
    }

    private void matchExistingCourses(List<RowWork> works, List<FileErrorItem> errors) {
        List<CourseMatchRow> all = courseMapper.selectAllForImport();
        Map<String, CourseMatchRow> byBvid = new HashMap<>();
        Map<String, CourseMatchRow> byNameAndSource = new HashMap<>();
        Set<String> deletedBvids = new HashSet<>();
        for (CourseMatchRow course : all) {
            if (Objects.equals(course.getDeleteFlag(), 0)) {
                if (course.getBvid() != null) {
                    byBvid.put(course.getBvid(), course);
                }
                byNameAndSource.put(nameSourceKey(course.getName(), course.getSource()), course);
            } else if (course.getBvid() != null) {
                deletedBvids.add(course.getBvid());
            }
        }
        for (RowWork work : works) {
            if (work.skip) {
                continue;
            }
            if (work.bvid != null) {
                CourseMatchRow matched = byBvid.get(work.bvid);
                if (matched != null) {
                    work.existingCourseId = matched.getId();
                } else if (deletedBvids.contains(work.bvid)) {
                    errors.add(new FileErrorItem(work.row, "BV号",
                            "该 BV 号与已删除课程冲突，请先恢复原记录"));
                }
            } else {
                CourseMatchRow matched = byNameAndSource.get(nameSourceKey(work.name, work.source));
                if (matched != null) {
                    work.existingCourseId = matched.getId();
                }
            }
        }
    }

    /* ---------------- 通用辅助 ---------------- */

    private SubjectAssignment resolveSubjects(List<Long> subjectIds, boolean nullMeansUnchanged) {
        if (subjectIds == null) {
            return nullMeansUnchanged ? null : new SubjectAssignment(null, List.of());
        }
        List<Long> cleaned = subjectIds.stream().filter(Objects::nonNull).distinct().toList();
        boolean hasOther = cleaned.contains(0L);
        if (hasOther && cleaned.size() > 1) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "「其他学科」不能与其他学科同时选择");
        }
        List<Long> positive = cleaned.stream().filter(id -> id > 0).toList();
        if (!positive.isEmpty() && subjectMapper.selectBatchIds(positive).size() != positive.size()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "所选学科不存在或已删除");
        }
        Long primary = positive.isEmpty() ? null : positive.get(0);
        List<Long> extra = positive.size() <= 1 ? List.of() : positive.subList(1, positive.size());
        return new SubjectAssignment(primary, extra);
    }

    private void replaceCourseSubjects(Long courseId, List<Long> extraSubjectIds) {
        Set<Long> desired = new HashSet<>(extraSubjectIds);
        List<CourseSubject> rows = courseSubjectMapper.selectAllByCourseIncludingDeleted(courseId);
        Map<Long, CourseSubject> bySubject = rows.stream()
                .collect(Collectors.toMap(CourseSubject::getSubjectId, Function.identity(), (a, b) -> a));
        LocalDateTime now = nowUtc();
        for (Long subjectId : desired) {
            CourseSubject row = bySubject.get(subjectId);
            if (row == null) {
                CourseSubject link = new CourseSubject();
                link.setCourseId(courseId);
                link.setSubjectId(subjectId);
                link.setCreatedAt(now);
                link.setUpdatedAt(now);
                try {
                    courseSubjectMapper.insert(link);
                } catch (DuplicateKeyException ex) {
                    courseSubjectMapper.selectAllByCourseIncludingDeleted(courseId).stream()
                            .filter(existing -> Objects.equals(existing.getSubjectId(), subjectId))
                            .findFirst()
                            .ifPresent(existing -> courseSubjectMapper.restore(existing.getId(), now));
                }
            } else if (!Objects.equals(row.getDeleteFlag(), 0)) {
                courseSubjectMapper.restore(row.getId(), now);
            }
        }
        for (CourseSubject row : rows) {
            if (Objects.equals(row.getDeleteFlag(), 0) && !desired.contains(row.getSubjectId())) {
                courseSubjectMapper.markDeleted(row.getId(), now);
            }
        }
    }

    private CourseResponse loadResponse(Long id) {
        Course course = requireCourse(id);
        List<CourseSubjectNameRow> links = courseSubjectMapper.selectNamesByCourseIds(List.of(id));
        Set<Long> subjectIds = new HashSet<>();
        if (course.getSubjectId() != null) {
            subjectIds.add(course.getSubjectId());
        }
        links.forEach(link -> subjectIds.add(link.getSubjectId()));
        Map<Long, Subject> subjectById = subjectIds.isEmpty()
                ? Map.of()
                : subjectMapper.selectBatchIds(subjectIds).stream()
                        .collect(Collectors.toMap(Subject::getId, Function.identity()));
        return toResponse(course, links, subjectById);
    }

    private CourseResponse toResponse(Course course, List<CourseSubjectNameRow> links,
                                      Map<Long, Subject> subjectById) {
        List<CourseSubjectItem> subjects = new ArrayList<>();
        if (course.getSubjectId() != null) {
            Subject primary = subjectById.get(course.getSubjectId());
            if (primary != null) {
                subjects.add(new CourseSubjectItem(primary.getId(), primary.getName(), true));
            }
        }
        for (CourseSubjectNameRow link : links == null ? List.<CourseSubjectNameRow>of() : links) {
            if (!Objects.equals(link.getSubjectId(), course.getSubjectId())) {
                subjects.add(new CourseSubjectItem(link.getSubjectId(), link.getSubjectName(), false));
            }
        }
        return new CourseResponse(
                course.getId(),
                course.getName(),
                course.getCoverUrl(),
                course.getDurationMinutes(),
                course.getSource(),
                course.getLink(),
                course.getBvid(),
                course.getSubjectId(),
                subjects,
                course.getCreatedAt());
    }

    private Course requireCourse(Long id) {
        Course course = id == null ? null : courseMapper.selectById(id);
        if (course == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "课程不存在");
        }
        return course;
    }

    private void ensureBvidAvailable(String bvid, Long excludeId) {
        if (bvid == null) {
            return;
        }
        Long existingId = courseMapper.selectIdByBvidIncludingDeleted(bvid);
        if (existingId != null && !existingId.equals(excludeId)) {
            throw bvidTaken();
        }
    }

    private BusinessException bvidTaken() {
        return new BusinessException(ErrorCode.ADMIN_NAME_TAKEN,
                "BV 号已存在（含已删除课程），请更换");
    }

    private List<Subject> activeSubjects() {
        return subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                .orderByAsc(Subject::getSortOrder)
                .orderByAsc(Subject::getId));
    }

    private String previewKey(String token) {
        Long adminId = SecurityUtils.requireUser().id();
        return PREVIEW_PREFIX + adminId + ":" + token;
    }

    private void cachePreview(String token, CourseImportPayload payload) {
        try {
            String json = objectMapper.writeValueAsString(payload);
            redis.opsForValue().set(previewKey(token), json, PREVIEW_TTL);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }

    private void publishImportLog(String fileName, int created, int updated) {
        String targetName = String.format("批量导入《%s》：新增 %d 门，更新 %d 门",
                fileName == null ? "导入文件" : fileName, created, updated);
        if (targetName.length() > 250) {
            targetName = targetName.substring(0, 250);
        }
        String finalTargetName = targetName;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    operationLogPublisher.publishCurrent("其他", "课程", finalTargetName);
                }
            });
        } else {
            operationLogPublisher.publishCurrent("其他", "课程", finalTargetName);
        }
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

    private Integer parseMinutes(String raw) {
        try {
            BigDecimal value = new BigDecimal(raw.replace(",", "").trim());
            int minutes = value.intValueExact();
            return minutes >= 0 && minutes <= 1000000 ? minutes : null;
        } catch (NumberFormatException | ArithmeticException ex) {
            return null;
        }
    }

    private Integer parseSource(String raw) {
        String value = raw.trim();
        if ("B站".equals(value) || "b站".equalsIgnoreCase(value) || "1".equals(value)) {
            return 1;
        }
        if ("其他".equals(value) || "2".equals(value)) {
            return 2;
        }
        return null;
    }

    private String nameSourceKey(String name, Integer source) {
        return (name == null ? "" : name) + "|" + (source == null ? 1 : source);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String bilibiliUrl(String bvid) {
        return "https://www.bilibili.com/video/" + bvid;
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private void writeTemplateRow(Row row, String... values) {
        for (int i = 0; i < values.length; i++) {
            row.createCell(i).setCellValue(values[i]);
        }
    }

    private record SubjectAssignment(Long primarySubjectId, List<Long> extraSubjectIds) {
    }

    private static final class RowWork {
        private int row;
        private String name = "";
        private String subjectRaw;
        private String coverUrl;
        private String link;
        private String bvid;
        private int durationMinutes;
        private int source = 1;
        private Long primarySubjectId;
        private final List<Long> extraSubjectIds = new ArrayList<>();
        private final List<String> subjectNames = new ArrayList<>();
        private final List<String> warnings = new ArrayList<>();
        private Long existingCourseId;
        private boolean skip;
    }
}

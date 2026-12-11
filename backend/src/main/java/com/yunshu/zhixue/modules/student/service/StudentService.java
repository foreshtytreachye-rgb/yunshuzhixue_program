package com.yunshu.zhixue.modules.student.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.student.dto.StudentBatchIdsRequest;
import com.yunshu.zhixue.modules.student.dto.StudentBatchStatusRequest;
import com.yunshu.zhixue.modules.student.dto.StudentDetailResponse;
import com.yunshu.zhixue.modules.student.dto.StudentInterviewCountRow;
import com.yunshu.zhixue.modules.student.dto.StudentInterviewResponse;
import com.yunshu.zhixue.modules.student.dto.StudentInterviewRow;
import com.yunshu.zhixue.modules.student.dto.StudentPracticeStatRow;
import com.yunshu.zhixue.modules.student.dto.StudentRow;
import com.yunshu.zhixue.modules.student.dto.StudentRowResponse;
import com.yunshu.zhixue.modules.student.dto.StudentStatusRequest;
import com.yunshu.zhixue.modules.student.entity.Student;
import com.yunshu.zhixue.modules.student.mapper.StudentMapper;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 学员管理（A-U01 ~ A-U08）。 */
@Service
public class StudentService {

    private static final int MAX_BATCH = 100;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final ZoneOffset UTC = ZoneOffset.UTC;
    private static final DateTimeFormatter EXPORT_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final DateTimeFormatter FILE_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final String[] EXPORT_HEADERS = {
            "学员昵称", "手机号", "邮箱", "注册时间", "最后登录",
            "学习天数", "刷题总数", "正确率", "面试次数", "状态"
    };

    private final StudentMapper studentMapper;

    public StudentService(StudentMapper studentMapper) {
        this.studentMapper = studentMapper;
    }

    /* ---------------- A-U01 列表 ---------------- */

    public PageResult<StudentRowResponse> list(String keyword, Integer status, int page, int pageSize) {
        validateStatus(status);
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        IPage<StudentRow> result = studentMapper.selectStudentPage(
                new Page<>(safePage, safeSize), trimToNull(keyword), status);
        List<Long> ids = result.getRecords().stream().map(StudentRow::getId).toList();
        Map<Long, StudentPracticeStatRow> practiceStats = loadPracticeStats(ids);
        Map<Long, Long> interviewCounts = loadInterviewCounts(ids);
        List<StudentRowResponse> list = result.getRecords().stream()
                .map(row -> toRowResponse(row, practiceStats.get(row.getId()),
                        interviewCounts.getOrDefault(row.getId(), 0L)))
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    private StudentRowResponse toRowResponse(StudentRow row, StudentPracticeStatRow stat,
                                             long interviewCount) {
        return new StudentRowResponse(
                row.getId(),
                row.getNickname(),
                row.getAvatar(),
                row.getMobile(),
                row.getCreatedAt(),
                row.getLastLoginAt(),
                row.getStatus(),
                stat == null ? 0 : longValue(stat.getStudyDays()),
                stat == null ? 0 : longValue(stat.getPracticeCount()),
                interviewCount);
    }

    /* ---------------- A-U06 详情 + 学习统计 ---------------- */

    public StudentDetailResponse detail(Long id) {
        Student student = requireStudent(id);
        StudentPracticeStatRow stat = loadPracticeStats(List.of(id)).get(id);
        long interviewCount = loadInterviewCounts(List.of(id)).getOrDefault(id, 0L);
        return new StudentDetailResponse(
                student.getId(),
                student.getNickname(),
                student.getAvatar(),
                student.getMobile(),
                student.getEmail(),
                student.getGender(),
                student.getCreatedAt(),
                student.getLastLoginAt(),
                student.getStatus(),
                stat == null ? 0 : longValue(stat.getStudyDays()),
                studentMapper.countCourseCompletions(id),
                stat == null ? 0 : longValue(stat.getPracticeCount()),
                accuracyRate(stat),
                interviewCount);
    }

    /* ---------------- A-U07 面试记录 ---------------- */

    public PageResult<StudentInterviewResponse> interviews(Long id, int page, int pageSize) {
        requireStudent(id);
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 5 : Math.min(pageSize, 100);
        IPage<StudentInterviewRow> result = studentMapper.selectInterviewPage(
                new Page<>(safePage, safeSize), id);
        List<StudentInterviewResponse> list = result.getRecords().stream()
                .map(row -> new StudentInterviewResponse(
                        row.getId(),
                        row.getCompletedAt(),
                        row.getSubjectName(),
                        row.getDifficulty(),
                        row.getQuestionCount(),
                        row.getOverallScore()))
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    /* ---------------- A-U02 启用 / 禁用 ---------------- */

    @Transactional
    public void updateStatus(Long id, StudentStatusRequest request) {
        requireStudent(id);
        studentMapper.update(null, Wrappers.<Student>lambdaUpdate()
                .eq(Student::getId, id)
                .set(Student::getStatus, request.status())
                .set(Student::getUpdatedAt, nowUtc()));
    }

    /* ---------------- A-U03 批量启用 / 禁用 ---------------- */

    @Transactional
    public void batchStatus(StudentBatchStatusRequest request) {
        List<Long> ids = normalizeIds(request.ids());
        requireAllExist(ids);
        studentMapper.update(null, Wrappers.<Student>lambdaUpdate()
                .in(Student::getId, ids)
                .set(Student::getStatus, request.status())
                .set(Student::getUpdatedAt, nowUtc()));
    }

    /* ---------------- A-U04 删除 ---------------- */

    @Transactional
    public void delete(Long id) {
        requireStudent(id);
        studentMapper.deleteById(id);
    }

    /* ---------------- A-U05 批量删除 ---------------- */

    @Transactional
    public void batchDelete(StudentBatchIdsRequest request) {
        List<Long> ids = normalizeIds(request.ids());
        requireAllExist(ids);
        studentMapper.delete(Wrappers.<Student>lambdaQuery().in(Student::getId, ids));
    }

    /* ---------------- A-U08 导出 ---------------- */

    public byte[] export(String keyword, Integer status) {
        validateStatus(status);
        List<StudentRow> rows = studentMapper.selectForExport(trimToNull(keyword), status);
        List<Long> ids = rows.stream().map(StudentRow::getId).toList();
        Map<Long, StudentPracticeStatRow> practiceStats = loadPracticeStats(ids);
        Map<Long, Long> interviewCounts = loadInterviewCounts(ids);

        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("学员列表");
            Row header = sheet.createRow(0);
            for (int i = 0; i < EXPORT_HEADERS.length; i++) {
                header.createCell(i).setCellValue(EXPORT_HEADERS[i]);
                sheet.setColumnWidth(i, 20 * 256);
            }
            int rowIndex = 1;
            for (StudentRow student : rows) {
                StudentPracticeStatRow stat = practiceStats.get(student.getId());
                long practiceCount = stat == null ? 0 : longValue(stat.getPracticeCount());
                String[] values = {
                        student.getNickname(),
                        student.getMobile(),
                        student.getEmail() == null ? "" : student.getEmail(),
                        formatExportTime(student.getCreatedAt()),
                        formatExportTime(student.getLastLoginAt()),
                        String.valueOf(stat == null ? 0 : longValue(stat.getStudyDays())),
                        String.valueOf(practiceCount),
                        accuracyRate(stat) + "%",
                        String.valueOf(interviewCounts.getOrDefault(student.getId(), 0L)),
                        Objects.equals(student.getStatus(), 1) ? "已启用" : "已禁用"
                };
                Row row = sheet.createRow(rowIndex++);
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
        return "学员列表_" + LocalDateTime.now(SHANGHAI).format(FILE_TIME) + ".xlsx";
    }

    /* ---------------- 聚合 / 通用 ---------------- */

    private Map<Long, StudentPracticeStatRow> loadPracticeStats(List<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return studentMapper.selectPracticeStats(ids).stream()
                .collect(Collectors.toMap(StudentPracticeStatRow::getStudentId, Function.identity(),
                        (first, second) -> first));
    }

    private Map<Long, Long> loadInterviewCounts(List<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        return studentMapper.selectInterviewCounts(ids).stream()
                .collect(Collectors.toMap(StudentInterviewCountRow::getStudentId,
                        row -> longValue(row.getInterviewCount()), (first, second) -> first));
    }

    private int accuracyRate(StudentPracticeStatRow stat) {
        long count = stat == null ? 0 : longValue(stat.getPracticeCount());
        long correct = stat == null ? 0 : longValue(stat.getCorrectCount());
        return count == 0 ? 0 : (int) Math.round(correct * 100.0 / count);
    }

    private void validateStatus(Integer status) {
        if (status != null && status != 0 && status != 1) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "状态只能为 1 已启用 / 0 已禁用");
        }
    }

    private Student requireStudent(Long id) {
        Student student = id == null ? null : studentMapper.selectById(id);
        if (student == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学员不存在");
        }
        return student;
    }

    private void requireAllExist(List<Long> ids) {
        if (studentMapper.selectBatchIds(ids).size() != ids.size()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "部分学员不存在或已被删除");
        }
    }

    private List<Long> normalizeIds(List<Long> raw) {
        if (raw == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择学员");
        }
        List<Long> ids = raw.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择学员");
        }
        if (ids.stream().anyMatch(id -> id <= 0)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "学员 ID 不合法");
        }
        if (ids.size() > MAX_BATCH) {
            throw new BusinessException(ErrorCode.PARAM_INVALID,
                    "单次最多操作 " + MAX_BATCH + " 位学员");
        }
        return ids;
    }

    private String formatExportTime(LocalDateTime utcTime) {
        if (utcTime == null) {
            return "";
        }
        return utcTime.atZone(UTC).withZoneSameInstant(SHANGHAI)
                .toLocalDateTime().format(EXPORT_TIME);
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
        return LocalDateTime.now(UTC);
    }
}

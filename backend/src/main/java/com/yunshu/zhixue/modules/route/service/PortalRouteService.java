package com.yunshu.zhixue.modules.route.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.route.dto.PortalRouteCourseItem;
import com.yunshu.zhixue.modules.route.dto.PortalRouteCourseRow;
import com.yunshu.zhixue.modules.route.dto.PortalRouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.PortalRouteProgress;
import com.yunshu.zhixue.modules.route.dto.PortalRouteSubjectNode;
import com.yunshu.zhixue.modules.route.dto.PortalRouteSummary;
import com.yunshu.zhixue.modules.route.dto.RouteCompletionRow;
import com.yunshu.zhixue.modules.route.entity.LearningRoute;
import com.yunshu.zhixue.modules.route.entity.RouteCourse;
import com.yunshu.zhixue.modules.route.entity.RouteCourseCompletion;
import com.yunshu.zhixue.modules.route.mapper.LearningRouteMapper;
import com.yunshu.zhixue.modules.route.mapper.RouteCourseCompletionMapper;
import com.yunshu.zhixue.modules.route.mapper.RouteCourseMapper;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/** 学员端学习路线浏览与完成勾选（P-R01~P-R03）。 */
@Service
public class PortalRouteService {

    private static final int STATUS_ENABLED = 1;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final SubjectMapper subjectMapper;
    private final LearningRouteMapper learningRouteMapper;
    private final RouteCourseMapper routeCourseMapper;
    private final RouteCourseCompletionMapper completionMapper;

    public PortalRouteService(SubjectMapper subjectMapper,
                              LearningRouteMapper learningRouteMapper,
                              RouteCourseMapper routeCourseMapper,
                              RouteCourseCompletionMapper completionMapper) {
        this.subjectMapper = subjectMapper;
        this.learningRouteMapper = learningRouteMapper;
        this.routeCourseMapper = routeCourseMapper;
        this.completionMapper = completionMapper;
    }

    /* ---------------- P-R01 学科与路线列表 ---------------- */

    public List<PortalRouteSubjectNode> list(Long studentId) {
        List<Subject> subjects = subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                .orderByAsc(Subject::getSortOrder)
                .orderByAsc(Subject::getId));
        List<LearningRoute> routes = learningRouteMapper.selectList(Wrappers.<LearningRoute>lambdaQuery()
                .eq(LearningRoute::getStatus, STATUS_ENABLED)
                .orderByAsc(LearningRoute::getId));
        Map<Long, List<PortalRouteCourseRow>> rowsByRoute = routeCourseMapper.selectPortalActiveCourses().stream()
                .collect(Collectors.groupingBy(PortalRouteCourseRow::getRouteId,
                        LinkedHashMap::new, Collectors.toList()));
        Map<Long, LocalDateTime> completionByRouteCourse = completions(studentId);
        Map<Long, List<LearningRoute>> routesBySubject = routes.stream()
                .collect(Collectors.groupingBy(LearningRoute::getSubjectId));

        List<PortalRouteSubjectNode> nodes = new ArrayList<>(subjects.size());
        for (Subject subject : subjects) {
            List<PortalRouteSummary> summaries = new ArrayList<>();
            // 学科级统计：同一课程跨路线只计一次；任一所在路线课程完成即视为该课程已学完
            Map<Long, Boolean> courseCompleted = new LinkedHashMap<>();

            for (LearningRoute route : routesBySubject.getOrDefault(subject.getId(), List.of())) {
                List<PortalRouteCourseRow> rows = rowsByRoute.getOrDefault(route.getId(), List.of());
                long completed = 0;
                LocalDateTime lastCompletedAt = null;
                for (PortalRouteCourseRow row : rows) {
                    LocalDateTime at = completionByRouteCourse.get(row.getRouteCourseId());
                    boolean done = at != null;
                    if (at != null) {
                        completed++;
                        if (lastCompletedAt == null || at.isAfter(lastCompletedAt)) {
                            lastCompletedAt = at;
                        }
                    }
                    courseCompleted.merge(row.getCourseId(), done, (left, right) -> left || right);
                }
                summaries.add(new PortalRouteSummary(
                        route.getId(),
                        route.getName(),
                        route.getTargetEducation(),
                        route.getDescription(),
                        rows.size(),
                        completed,
                        percent(completed, rows.size()),
                        toShanghai(lastCompletedAt)));
            }

            // 最近学习优先；无学习记录按创建顺序（id 升序）
            summaries.sort(Comparator
                    .comparing(PortalRouteSummary::lastCompletedAt,
                            Comparator.nullsLast(Comparator.reverseOrder()))
                    .thenComparing(PortalRouteSummary::id));

            long subjectCourseCount = courseCompleted.size();
            long subjectCompletedCount = courseCompleted.values().stream().filter(Boolean::booleanValue).count();
            nodes.add(new PortalRouteSubjectNode(
                    subject.getId(),
                    subject.getName(),
                    subject.getIcon(),
                    summaries.size(),
                    subjectCourseCount,
                    subjectCompletedCount,
                    percent(subjectCompletedCount, subjectCourseCount),
                    summaries));
        }
        return nodes;
    }

    /* ---------------- P-R02 路线详情 ---------------- */

    public PortalRouteDetailResponse detail(Long studentId, Long routeId) {
        LearningRoute route = learningRouteMapper.selectById(routeId);
        if (route == null || !Objects.equals(route.getStatus(), STATUS_ENABLED)) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "路线不存在、已删除或未启用");
        }
        Map<Long, LocalDateTime> completionByRouteCourse = completions(studentId);
        List<PortalRouteCourseItem> courses = routeCourseMapper.selectPortalActiveByRoute(routeId).stream()
                .map(row -> new PortalRouteCourseItem(
                        row.getRouteCourseId(),
                        row.getCourseId(),
                        row.getName(),
                        row.getBvid(),
                        row.getDurationMinutes(),
                        row.getSource(),
                        row.getCoverUrl(),
                        completionByRouteCourse.containsKey(row.getRouteCourseId()),
                        row.getSortOrder()))
                .toList();
        return new PortalRouteDetailResponse(
                route.getId(),
                route.getName(),
                route.getSubjectId(),
                route.getTargetEducation(),
                route.getDescription(),
                courses);
    }

    /* ---------------- P-R03 标记课程完成 ---------------- */

    @Transactional
    public PortalRouteProgress complete(Long studentId, Long routeCourseId, Long courseId) {
        RouteCourse routeCourse = routeCourseMapper.selectById(routeCourseId);
        if (routeCourse == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "路线课程不存在或已删除");
        }
        LearningRoute route = learningRouteMapper.selectById(routeCourse.getRouteId());
        if (route == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "路线不存在或已删除");
        }
        if (!Objects.equals(route.getStatus(), STATUS_ENABLED)) {
            throw new BusinessException(ErrorCode.CONFLICT, "路线未启用，无法标记完成");
        }
        if (!Objects.equals(routeCourse.getCourseId(), courseId)) {
            throw new BusinessException(ErrorCode.CONFLICT, "课程不属于该路线");
        }

        Long existing = completionMapper.selectCount(Wrappers.<RouteCourseCompletion>lambdaQuery()
                .eq(RouteCourseCompletion::getStudentId, studentId)
                .eq(RouteCourseCompletion::getRouteCourseId, routeCourseId));
        if (existing == null || existing == 0) {
            LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
            RouteCourseCompletion completion = new RouteCourseCompletion();
            completion.setStudentId(studentId);
            completion.setRouteCourseId(routeCourseId);
            completion.setCompletedAt(now);
            completion.setCreatedAt(now);
            completion.setUpdatedAt(now);
            try {
                completionMapper.insert(completion);
            } catch (DuplicateKeyException ignored) {
                // 并发重复标记：依赖唯一键保证幂等
            }
        }
        return progress(route.getId(), studentId);
    }

    private PortalRouteProgress progress(Long routeId, Long studentId) {
        List<PortalRouteCourseRow> rows = routeCourseMapper.selectPortalActiveByRoute(routeId);
        Map<Long, LocalDateTime> completionByRouteCourse = completions(studentId);
        long completed = rows.stream()
                .filter(row -> completionByRouteCourse.containsKey(row.getRouteCourseId()))
                .count();
        return new PortalRouteProgress(rows.size(), completed, percent(completed, rows.size()));
    }

    private Map<Long, LocalDateTime> completions(Long studentId) {
        Map<Long, LocalDateTime> result = new HashMap<>();
        for (RouteCompletionRow row : completionMapper.selectByStudent(studentId)) {
            result.merge(row.getRouteCourseId(), row.getCompletedAt(),
                    (left, right) -> left.isAfter(right) ? left : right);
        }
        return result;
    }

    private int percent(long completed, long total) {
        if (total <= 0) {
            return 0;
        }
        return (int) Math.round(completed * 100.0 / total);
    }

    private LocalDateTime toShanghai(LocalDateTime utc) {
        if (utc == null) {
            return null;
        }
        return utc.atZone(ZoneOffset.UTC).withZoneSameInstant(SHANGHAI).toLocalDateTime();
    }
}

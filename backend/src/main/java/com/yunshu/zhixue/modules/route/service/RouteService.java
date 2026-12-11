package com.yunshu.zhixue.modules.route.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.route.dto.CourseCandidateRow;
import com.yunshu.zhixue.modules.route.dto.RouteCandidateGroup;
import com.yunshu.zhixue.modules.route.dto.RouteCandidatesResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCardResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCourseAddResult;
import com.yunshu.zhixue.modules.route.dto.RouteCourseCandidate;
import com.yunshu.zhixue.modules.route.dto.RouteCourseDetail;
import com.yunshu.zhixue.modules.route.dto.RouteCourseIdsRequest;
import com.yunshu.zhixue.modules.route.dto.RouteCourseOption;
import com.yunshu.zhixue.modules.route.dto.RouteCourseOptionsResponse;
import com.yunshu.zhixue.modules.route.dto.RouteCoursePreview;
import com.yunshu.zhixue.modules.route.dto.RouteCourseRow;
import com.yunshu.zhixue.modules.route.dto.RouteDetailResponse;
import com.yunshu.zhixue.modules.route.dto.RouteSaveRequest;
import com.yunshu.zhixue.modules.route.dto.RouteStatusRequest;
import com.yunshu.zhixue.modules.route.dto.RouteSubjectLinkRow;
import com.yunshu.zhixue.modules.route.dto.RouteSubjectOption;
import com.yunshu.zhixue.modules.route.entity.LearningRoute;
import com.yunshu.zhixue.modules.route.entity.RouteCourse;
import com.yunshu.zhixue.modules.route.mapper.LearningRouteMapper;
import com.yunshu.zhixue.modules.route.mapper.RouteCourseMapper;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.dao.DuplicateKeyException;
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

/** 学习路线管理（A-R01~A-R12）。 */
@Service
public class RouteService {

    private static final int PREVIEW_LIMIT = 4;
    private static final String STATUS_ENABLED = "启用";
    private static final String STATUS_DISABLED = "禁用";
    private static final String OTHER_SUBJECT_LABEL = "其他学科";

    private final LearningRouteMapper learningRouteMapper;
    private final RouteCourseMapper routeCourseMapper;
    private final SubjectMapper subjectMapper;

    public RouteService(LearningRouteMapper learningRouteMapper,
                        RouteCourseMapper routeCourseMapper,
                        SubjectMapper subjectMapper) {
        this.learningRouteMapper = learningRouteMapper;
        this.routeCourseMapper = routeCourseMapper;
        this.subjectMapper = subjectMapper;
    }

    /* ---------------- A-R01 卡片列表 ---------------- */

    public List<RouteCardResponse> list() {
        List<LearningRoute> routes = learningRouteMapper.selectList(
                Wrappers.<LearningRoute>lambdaQuery().orderByDesc(LearningRoute::getId));
        if (routes.isEmpty()) {
            return List.of();
        }
        Map<Long, List<RouteCourseRow>> rowsByRoute = routeCourseMapper.selectActiveByAllRoutes().stream()
                .collect(Collectors.groupingBy(RouteCourseRow::getRouteId,
                        LinkedHashMap::new, Collectors.toList()));
        Map<Long, Subject> subjects = subjectMap();
        return routes.stream()
                .map(route -> toCard(route, rowsByRoute.getOrDefault(route.getId(), List.of()), subjects))
                .toList();
    }

    /* ---------------- A-R02 新建 ---------------- */

    @Transactional
    public RouteCardResponse create(RouteSaveRequest request) {
        Subject subject = requireSubject(request.subjectId());
        LocalDateTime now = nowUtc();
        LearningRoute route = new LearningRoute();
        route.setName(request.name().trim());
        route.setSubjectId(subject.getId());
        route.setStatus(request.status() == null ? 1 : request.status());
        route.setIcon(trimToNull(request.icon()));
        route.setTargetEducation(trimToNull(request.targetEducation()));
        route.setDescription(trimToNull(request.description()));
        route.setCreatedAt(now);
        route.setUpdatedAt(now);
        learningRouteMapper.insert(route);
        return toCard(route, List.of(), Map.of(subject.getId(), subject));
    }

    /* ---------------- A-R03 编辑基本信息 ---------------- */

    @Transactional
    public void update(Long id, RouteSaveRequest request) {
        LearningRoute route = requireRoute(id);
        Subject subject = requireSubject(request.subjectId());
        int status = request.status() == null ? route.getStatus() : request.status();
        LambdaUpdateWrapper<LearningRoute> update = Wrappers.<LearningRoute>lambdaUpdate()
                .eq(LearningRoute::getId, id)
                .set(LearningRoute::getName, request.name().trim())
                .set(LearningRoute::getSubjectId, subject.getId())
                .set(LearningRoute::getStatus, status)
                .set(LearningRoute::getIcon, trimToNull(request.icon()))
                .set(LearningRoute::getTargetEducation, trimToNull(request.targetEducation()))
                .set(LearningRoute::getDescription, trimToNull(request.description()))
                .set(LearningRoute::getUpdatedAt, nowUtc());
        learningRouteMapper.update(null, update);
    }

    /* ---------------- A-R04 启用 / 禁用 ---------------- */

    @Transactional
    public void updateStatus(Long id, RouteStatusRequest request) {
        requireRoute(id);
        learningRouteMapper.update(null, Wrappers.<LearningRoute>lambdaUpdate()
                .eq(LearningRoute::getId, id)
                .set(LearningRoute::getStatus, request.status())
                .set(LearningRoute::getUpdatedAt, nowUtc()));
    }

    /* ---------------- A-R05 删除 ---------------- */

    @Transactional
    public void delete(Long id) {
        requireRoute(id);
        learningRouteMapper.deleteById(id);
        // 级联逻辑删除关联行（完成记录保留，路线已不可见）
        routeCourseMapper.delete(Wrappers.<RouteCourse>lambdaQuery().eq(RouteCourse::getRouteId, id));
    }

    /* ---------------- A-R06 详情 ---------------- */

    public RouteDetailResponse detail(Long id) {
        LearningRoute route = requireRoute(id);
        List<RouteCourseRow> rows = routeCourseMapper.selectActiveByRoute(id);
        Map<Long, Subject> subjects = subjectMap();
        RouteCardResponse card = toCard(route, rows, subjects);
        List<RouteCourseDetail> courses = rows.stream()
                .map(row -> new RouteCourseDetail(row.getCourseId(), row.getName(), row.getBvid(),
                        row.getDurationMinutes(), row.getSortOrder()))
                .toList();
        return new RouteDetailResponse(
                card.id(), card.name(), card.icon(), card.subjectId(), card.subjectName(),
                card.targetEducation(), card.description(), card.status(), card.statusLabel(),
                card.courseCount(), card.totalDurationMinutes(), card.coursePreview(), courses);
    }

    /* ---------------- A-R07 批量添加课程 ---------------- */

    @Transactional
    public RouteCourseAddResult addCourses(Long id, RouteCourseIdsRequest request) {
        requireRoute(id);
        List<Long> courseIds = distinctCourseIds(request.courseIds(), false);
        ensureCoursesActive(courseIds);

        List<RouteCourse> existing = routeCourseMapper.selectAllByRouteIncludingDeleted(id);
        Set<Long> activeCourseIds = existing.stream()
                .filter(row -> Objects.equals(row.getDeleteFlag(), 0))
                .map(RouteCourse::getCourseId)
                .collect(Collectors.toSet());
        Map<Long, RouteCourse> byCourse = existing.stream()
                .collect(Collectors.toMap(RouteCourse::getCourseId, Function.identity(), (a, b) -> a));

        int sortOrder = routeCourseMapper.selectMaxSortOrder(id);
        LocalDateTime now = nowUtc();
        int added = 0;
        int skipped = 0;
        for (Long courseId : courseIds) {
            if (activeCourseIds.contains(courseId)) {
                skipped++;
                continue;
            }
            RouteCourse removed = byCourse.get(courseId);
            if (removed != null) {
                routeCourseMapper.restore(removed.getId(), ++sortOrder, now);
                added++;
                continue;
            }
            RouteCourse link = new RouteCourse();
            link.setRouteId(id);
            link.setCourseId(courseId);
            link.setSortOrder(++sortOrder);
            link.setCreatedAt(now);
            link.setUpdatedAt(now);
            try {
                routeCourseMapper.insert(link);
                added++;
            } catch (DuplicateKeyException ex) {
                skipped++;
            }
        }
        return new RouteCourseAddResult(added, skipped);
    }

    /* ---------------- A-R08 移除课程 ---------------- */

    @Transactional
    public void removeCourse(Long id, Long courseId) {
        requireRoute(id);
        RouteCourse link = routeCourseMapper.selectAllByRouteIncludingDeleted(id).stream()
                .filter(row -> Objects.equals(row.getDeleteFlag(), 0))
                .filter(row -> Objects.equals(row.getCourseId(), courseId))
                .findFirst()
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "该课程不在路线中"));
        routeCourseMapper.markDeleted(link.getId(), nowUtc());
    }

    /* ---------------- A-R09 课程排序 ---------------- */

    @Transactional
    public void sortCourses(Long id, RouteCourseIdsRequest request) {
        requireRoute(id);
        if (request.courseIds() == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "课程列表不能为空");
        }
        List<Long> courseIds = request.courseIds().stream().filter(Objects::nonNull).toList();
        if (courseIds.stream().anyMatch(courseId -> courseId <= 0)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "课程 ID 不合法");
        }
        Set<Long> distinct = new HashSet<>(courseIds);
        if (distinct.size() != courseIds.size()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "课程列表存在重复项，请刷新后重试");
        }
        Map<Long, RouteCourse> activeByCourse = routeCourseMapper.selectAllByRouteIncludingDeleted(id).stream()
                .filter(row -> Objects.equals(row.getDeleteFlag(), 0))
                .collect(Collectors.toMap(RouteCourse::getCourseId, Function.identity(), (a, b) -> a));
        if (!activeByCourse.keySet().equals(distinct)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "课程列表与当前路线不一致，请刷新后重试");
        }
        LocalDateTime now = nowUtc();
        for (int index = 0; index < courseIds.size(); index++) {
            routeCourseMapper.updateSortOrder(activeByCourse.get(courseIds.get(index)).getId(),
                    index + 1, now);
        }
    }

    /* ---------------- A-R10 学科字典 ---------------- */

    public List<RouteSubjectOption> subjectOptions() {
        return activeSubjects().stream()
                .map(subject -> new RouteSubjectOption(subject.getId(), subject.getName()))
                .toList();
    }

    /* ---------------- A-R12 新建弹窗的学科课程选项 ---------------- */

    public RouteCourseOptionsResponse courseOptions(Long subjectId, String keyword) {
        Subject subject = requireSubject(subjectId);
        Map<Long, Set<Long>> links = linksByCourse();
        List<RouteCourseOption> courses = routeCourseMapper.selectActiveCourses(trimToNull(keyword)).stream()
                .filter(course -> matchesSubject(course, links, subjectId))
                .map(course -> new RouteCourseOption(course.getCourseId(), course.getName(),
                        course.getBvid(), course.getDurationMinutes()))
                .toList();
        return new RouteCourseOptionsResponse(subject.getId(), subject.getName(), courses);
    }

    /* ---------------- A-R11 候选课程（详情页「从课程库添加」） ---------------- */

    public RouteCandidatesResponse courseCandidates(Long id, String keyword) {
        LearningRoute route = requireRoute(id);
        Long subjectId = route.getSubjectId();
        Map<Long, Subject> subjects = subjectMap();
        Subject mainSubject = subjects.get(subjectId);
        Map<Long, Set<Long>> links = linksByCourse();
        Set<Long> added = routeCourseMapper.selectAllByRouteIncludingDeleted(id).stream()
                .filter(row -> Objects.equals(row.getDeleteFlag(), 0))
                .map(RouteCourse::getCourseId)
                .collect(Collectors.toSet());

        List<CourseCandidateRow> mainCourses = new ArrayList<>();
        Map<Long, List<CourseCandidateRow>> otherCourses = new LinkedHashMap<>();
        for (CourseCandidateRow course : routeCourseMapper.selectActiveCourses(trimToNull(keyword))) {
            if (matchesSubject(course, links, subjectId)) {
                mainCourses.add(course);
            } else {
                otherCourses.computeIfAbsent(course.getSubjectId(), key -> new ArrayList<>()).add(course);
            }
        }

        List<RouteCandidateGroup> groups = new ArrayList<>();
        groups.add(new RouteCandidateGroup(
                subjectId,
                mainSubject == null ? "学科#" + subjectId : mainSubject.getName(),
                true,
                mainCourses.stream().map(course -> toCandidate(course, added)).toList()));

        for (Subject subject : activeSubjects()) {
            List<CourseCandidateRow> courses = otherCourses.remove(subject.getId());
            if (courses != null && !courses.isEmpty()) {
                groups.add(new RouteCandidateGroup(subject.getId(), subject.getName(), false,
                        courses.stream().map(course -> toCandidate(course, added)).toList()));
            }
        }
        List<CourseCandidateRow> noSubject = otherCourses.remove(null);
        if (noSubject != null && !noSubject.isEmpty()) {
            groups.add(new RouteCandidateGroup(null, OTHER_SUBJECT_LABEL, false,
                    noSubject.stream().map(course -> toCandidate(course, added)).toList()));
        }
        otherCourses.forEach((otherSubjectId, courses) -> groups.add(new RouteCandidateGroup(
                otherSubjectId,
                "学科#" + otherSubjectId,
                false,
                courses.stream().map(course -> toCandidate(course, added)).toList())));
        return new RouteCandidatesResponse(id, groups);
    }

    /* ---------------- 辅助 ---------------- */

    private RouteCardResponse toCard(LearningRoute route, List<RouteCourseRow> rows,
                                     Map<Long, Subject> subjects) {
        Subject subject = subjects.get(route.getSubjectId());
        long totalMinutes = rows.stream()
                .map(RouteCourseRow::getDurationMinutes)
                .filter(Objects::nonNull)
                .mapToLong(Integer::longValue)
                .sum();
        List<RouteCoursePreview> preview = rows.stream()
                .limit(PREVIEW_LIMIT)
                .map(row -> new RouteCoursePreview(row.getCourseId(), row.getName(), row.getBvid(),
                        row.getDurationMinutes()))
                .toList();
        return new RouteCardResponse(
                route.getId(),
                route.getName(),
                route.getIcon(),
                route.getSubjectId(),
                subject == null ? "学科#" + route.getSubjectId() : subject.getName(),
                route.getTargetEducation(),
                route.getDescription(),
                route.getStatus(),
                Objects.equals(route.getStatus(), 1) ? STATUS_ENABLED : STATUS_DISABLED,
                rows.size(),
                totalMinutes,
                preview);
    }

    private RouteCourseCandidate toCandidate(CourseCandidateRow course, Set<Long> added) {
        return new RouteCourseCandidate(course.getCourseId(), course.getName(), course.getBvid(),
                course.getDurationMinutes(), added.contains(course.getCourseId()));
    }

    private boolean matchesSubject(CourseCandidateRow course, Map<Long, Set<Long>> links, Long subjectId) {
        if (Objects.equals(course.getSubjectId(), subjectId)) {
            return true;
        }
        return links.getOrDefault(course.getCourseId(), Set.of()).contains(subjectId);
    }

    private Map<Long, Set<Long>> linksByCourse() {
        Map<Long, Set<Long>> links = new HashMap<>();
        for (RouteSubjectLinkRow link : routeCourseMapper.selectActiveCourseSubjectLinks()) {
            links.computeIfAbsent(link.getCourseId(), key -> new HashSet<>()).add(link.getSubjectId());
        }
        return links;
    }

    private void ensureCoursesActive(List<Long> courseIds) {
        List<Long> active = routeCourseMapper.selectActiveCourseIds(courseIds);
        if (active.size() != courseIds.size()) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "课程不存在或已删除，请重新选择");
        }
    }

    private List<Long> distinctCourseIds(List<Long> raw, boolean allowEmpty) {
        if (raw == null) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择课程");
        }
        List<Long> ids = raw.stream().filter(Objects::nonNull).toList();
        if (ids.stream().anyMatch(id -> id <= 0)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "课程 ID 不合法");
        }
        List<Long> distinct = ids.stream().distinct().toList();
        if (!allowEmpty && distinct.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择要添加的课程");
        }
        return distinct;
    }

    private LearningRoute requireRoute(Long id) {
        LearningRoute route = id == null ? null : learningRouteMapper.selectById(id);
        if (route == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学习路线不存在");
        }
        return route;
    }

    private Subject requireSubject(Long id) {
        Subject subject = id == null ? null : subjectMapper.selectById(id);
        if (subject == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学科不存在或已删除");
        }
        return subject;
    }

    private List<Subject> activeSubjects() {
        return subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                .orderByAsc(Subject::getSortOrder)
                .orderByAsc(Subject::getId));
    }

    private Map<Long, Subject> subjectMap() {
        return activeSubjects().stream().collect(Collectors.toMap(Subject::getId, Function.identity()));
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

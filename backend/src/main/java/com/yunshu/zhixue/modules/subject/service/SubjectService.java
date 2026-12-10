package com.yunshu.zhixue.modules.subject.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.modules.subject.dto.SortMoveRequest;
import com.yunshu.zhixue.modules.subject.dto.StageCreateRequest;
import com.yunshu.zhixue.modules.subject.dto.StageQuestionRow;
import com.yunshu.zhixue.modules.subject.dto.StageResponse;
import com.yunshu.zhixue.modules.subject.dto.StageStatusRequest;
import com.yunshu.zhixue.modules.subject.dto.StageUpdateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectCreateRequest;
import com.yunshu.zhixue.modules.subject.dto.SubjectResponse;
import com.yunshu.zhixue.modules.subject.dto.SubjectStatRow;
import com.yunshu.zhixue.modules.subject.dto.SubjectStatsResponse;
import com.yunshu.zhixue.modules.subject.dto.SubjectUpdateRequest;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.StageMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** 学科与阶段管理（A-S01~A-S11）。 */
@Service
public class SubjectService {

    private static final String DEFAULT_THEME_COLOR = "#000000";
    private static final String DEFAULT_STAGE_ICON = "📘";

    private final SubjectMapper subjectMapper;
    private final StageMapper stageMapper;

    public SubjectService(SubjectMapper subjectMapper, StageMapper stageMapper) {
        this.subjectMapper = subjectMapper;
        this.stageMapper = stageMapper;
    }

    public SubjectStatsResponse stats() {
        return new SubjectStatsResponse(
                subjectMapper.countSubjects(),
                subjectMapper.countSubjectsWithStages(),
                subjectMapper.countStages(),
                subjectMapper.countQuestions());
    }

    public List<SubjectResponse> list() {
        List<Subject> subjects = subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                .orderByAsc(Subject::getSortOrder)
                .orderByAsc(Subject::getId));
        List<Stage> stages = stageMapper.selectList(Wrappers.<Stage>lambdaQuery()
                .orderByAsc(Stage::getSortOrder)
                .orderByAsc(Stage::getId));
        Map<Long, SubjectStatRow> stats = subjectMapper.selectStats().stream()
                .collect(Collectors.toMap(SubjectStatRow::getSubjectId, Function.identity()));
        Map<Long, Long> stageQuestionCounts = stageMapper.selectQuestionCounts().stream()
                .collect(Collectors.toMap(StageQuestionRow::getStageId,
                        row -> row.getQuestionCount() == null ? 0L : row.getQuestionCount()));
        Map<Long, List<Stage>> stagesBySubject = stages.stream()
                .collect(Collectors.groupingBy(Stage::getSubjectId, LinkedHashMap::new, Collectors.toList()));

        return subjects.stream().map(subject -> {
            SubjectStatRow stat = stats.get(subject.getId());
            List<StageResponse> stageResponses = stagesBySubject.getOrDefault(subject.getId(), List.of())
                    .stream()
                    .map(stage -> new StageResponse(
                            stage.getId(),
                            stage.getName(),
                            stage.getIcon(),
                            stage.getSortOrder(),
                            stage.getStatus(),
                            stageQuestionCounts.getOrDefault(stage.getId(), 0L)))
                    .toList();
            return new SubjectResponse(
                    subject.getId(),
                    subject.getName(),
                    subject.getIcon(),
                    subject.getDescription(),
                    subject.getThemeColor(),
                    subject.getSortOrder(),
                    stat == null ? 0L : stat.getCourseCount(),
                    stat == null ? 0L : stat.getRouteCount(),
                    stat == null ? 0L : stat.getQuestionCount(),
                    stageResponses);
        }).toList();
    }

    @Transactional
    public SubjectResponse create(SubjectCreateRequest request) {
        String name = request.name().trim();
        ensureSubjectNameAvailable(name, null);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Subject subject = new Subject();
        subject.setName(name);
        subject.setIcon(request.icon().trim());
        subject.setDescription(request.description().trim());
        subject.setThemeColor(themeColorOrDefault(request.themeColor()));
        subject.setSortOrder(request.sortOrder() == null ? nextSubjectSortOrder() : request.sortOrder());
        subject.setCreatedAt(now);
        subject.setUpdatedAt(now);
        try {
            subjectMapper.insert(subject);
        } catch (DuplicateKeyException ex) {
            throw subjectNameTaken();
        }
        return new SubjectResponse(subject.getId(), subject.getName(), subject.getIcon(),
                subject.getDescription(), subject.getThemeColor(), subject.getSortOrder(),
                0, 0, 0, List.of());
    }

    @Transactional
    public void update(Long id, SubjectUpdateRequest request) {
        Subject subject = requireSubject(id);
        String name = request.name().trim();
        ensureSubjectNameAvailable(name, id);

        subject.setName(name);
        subject.setIcon(request.icon().trim());
        subject.setDescription(request.description().trim());
        subject.setThemeColor(request.themeColor() == null
                ? subject.getThemeColor()
                : themeColorOrDefault(request.themeColor()));
        if (request.sortOrder() != null) {
            subject.setSortOrder(request.sortOrder());
        }
        subject.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        try {
            subjectMapper.updateById(subject);
        } catch (DuplicateKeyException ex) {
            throw subjectNameTaken();
        }
    }

    /** 上移 / 下移一格；首末位再移动为空操作。 */
    @Transactional
    public void move(SortMoveRequest request) {
        List<Subject> subjects = subjectMapper.selectList(Wrappers.<Subject>lambdaQuery()
                .orderByAsc(Subject::getSortOrder)
                .orderByAsc(Subject::getId));
        int index = indexOfSubject(subjects, request.id());
        if (index < 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学科不存在");
        }
        int target = "up".equals(request.move()) ? index - 1 : index + 1;
        if (target < 0 || target >= subjects.size()) {
            return;
        }
        swapSubjectOrder(subjects, index, target);
    }

    @Transactional
    public void delete(Long id) {
        requireSubject(id);
        long stageCount = subjectMapper.countStagesBySubject(id);
        long questionCount = subjectMapper.countQuestionsBySubject(id);
        long courseCount = subjectMapper.countCoursesBySubject(id);
        long routeCount = subjectMapper.countRoutesBySubject(id);
        if (stageCount + questionCount + courseCount + routeCount > 0) {
            throw new BusinessException(ErrorCode.REFERENCED_RESOURCE,
                    String.format("该学科关联 %d 个阶段、%d 道题目、%d 门课程、%d 条学习路线，请先删除或调整关联内容",
                            stageCount, questionCount, courseCount, routeCount));
        }
        subjectMapper.deleteById(id);
    }

    @Transactional
    public StageResponse createStage(Long subjectId, StageCreateRequest request) {
        requireSubject(subjectId);
        String name = request.name().trim();
        ensureStageNameAvailable(subjectId, name, null);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        Stage stage = new Stage();
        stage.setSubjectId(subjectId);
        stage.setName(name);
        stage.setIcon(iconOrDefault(request.icon()));
        stage.setSortOrder(request.sortOrder() == null ? nextStageSortOrder(subjectId) : request.sortOrder());
        stage.setStatus(1);
        stage.setCreatedAt(now);
        stage.setUpdatedAt(now);
        try {
            stageMapper.insert(stage);
        } catch (DuplicateKeyException ex) {
            throw stageNameTaken();
        }
        return new StageResponse(stage.getId(), stage.getName(), stage.getIcon(),
                stage.getSortOrder(), stage.getStatus(), 0);
    }

    @Transactional
    public void updateStage(Long subjectId, Long id, StageUpdateRequest request) {
        requireSubject(subjectId);
        Stage stage = requireStage(subjectId, id);
        String name = request.name().trim();
        ensureStageNameAvailable(subjectId, name, id);

        stage.setName(name);
        stage.setIcon(iconOrDefault(request.icon()));
        if (request.sortOrder() != null) {
            stage.setSortOrder(request.sortOrder());
        }
        stage.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        try {
            stageMapper.updateById(stage);
        } catch (DuplicateKeyException ex) {
            throw stageNameTaken();
        }
    }

    @Transactional
    public void moveStage(Long subjectId, SortMoveRequest request) {
        requireSubject(subjectId);
        List<Stage> stages = stageMapper.selectList(Wrappers.<Stage>lambdaQuery()
                .eq(Stage::getSubjectId, subjectId)
                .orderByAsc(Stage::getSortOrder)
                .orderByAsc(Stage::getId));
        int index = indexOfStage(stages, request.id());
        if (index < 0) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "阶段不存在");
        }
        int target = "up".equals(request.move()) ? index - 1 : index + 1;
        if (target < 0 || target >= stages.size()) {
            return;
        }
        swapStageOrder(stages, index, target);
    }

    @Transactional
    public void updateStageStatus(Long subjectId, Long id, StageStatusRequest request) {
        requireSubject(subjectId);
        Stage stage = requireStage(subjectId, id);
        stage.setStatus(request.status());
        stage.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
        stageMapper.updateById(stage);
    }

    @Transactional
    public void deleteStage(Long subjectId, Long id) {
        requireSubject(subjectId);
        requireStage(subjectId, id);
        long questionCount = stageMapper.countQuestionsByStage(id);
        if (questionCount > 0) {
            throw new BusinessException(ErrorCode.REFERENCED_RESOURCE,
                    String.format("该阶段下有 %d 道题目，请先删除关联题目", questionCount));
        }
        stageMapper.deleteById(id);
    }

    private void ensureSubjectNameAvailable(String name, Long excludeId) {
        var wrapper = Wrappers.<Subject>lambdaQuery().eq(Subject::getName, name);
        if (excludeId != null) {
            wrapper.ne(Subject::getId, excludeId);
        }
        if (subjectMapper.selectCount(wrapper) > 0) {
            throw subjectNameTaken();
        }
    }

    private void ensureStageNameAvailable(Long subjectId, String name, Long excludeId) {
        var wrapper = Wrappers.<Stage>lambdaQuery()
                .eq(Stage::getSubjectId, subjectId)
                .eq(Stage::getName, name);
        if (excludeId != null) {
            wrapper.ne(Stage::getId, excludeId);
        }
        if (stageMapper.selectCount(wrapper) > 0) {
            throw stageNameTaken();
        }
    }

    private BusinessException subjectNameTaken() {
        return new BusinessException(ErrorCode.ADMIN_NAME_TAKEN,
                "学科名称已存在（含已删除记录），请更换名称");
    }

    private BusinessException stageNameTaken() {
        return new BusinessException(ErrorCode.ADMIN_NAME_TAKEN,
                "同一学科下阶段名称已存在（含已删除记录），请更换名称");
    }

    private Subject requireSubject(Long id) {
        Subject subject = id == null ? null : subjectMapper.selectById(id);
        if (subject == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "学科不存在");
        }
        return subject;
    }

    private Stage requireStage(Long subjectId, Long id) {
        Stage stage = id == null ? null : stageMapper.selectById(id);
        if (stage == null || !subjectId.equals(stage.getSubjectId())) {
            throw new BusinessException(ErrorCode.NOT_FOUND, "阶段不存在");
        }
        return stage;
    }

    private int nextSubjectSortOrder() {
        Subject last = subjectMapper.selectOne(Wrappers.<Subject>lambdaQuery()
                .orderByDesc(Subject::getSortOrder)
                .orderByDesc(Subject::getId)
                .last("LIMIT 1"));
        return last == null || last.getSortOrder() == null ? 1 : last.getSortOrder() + 1;
    }

    private int nextStageSortOrder(Long subjectId) {
        Stage last = stageMapper.selectOne(Wrappers.<Stage>lambdaQuery()
                .eq(Stage::getSubjectId, subjectId)
                .orderByDesc(Stage::getSortOrder)
                .orderByDesc(Stage::getId)
                .last("LIMIT 1"));
        return last == null || last.getSortOrder() == null ? 1 : last.getSortOrder() + 1;
    }

    private void swapSubjectOrder(List<Subject> subjects, int index, int target) {
        Subject current = subjects.get(index);
        Subject neighbor = subjects.get(target);
        int currentSort = current.getSortOrder() == null ? 0 : current.getSortOrder();
        int neighborSort = neighbor.getSortOrder() == null ? 0 : neighbor.getSortOrder();
        if (currentSort == neighborSort) {
            // 排序号相同（历史数据或手工录入）时按当前展示顺序重排，保证每次移动都可见
            int base = 1;
            for (int i = 0; i < subjects.size(); i++) {
                Subject item = subjects.get(i);
                item.setSortOrder(base + i);
                item.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
                subjectMapper.updateById(item);
            }
            current.setSortOrder(base + target);
            neighbor.setSortOrder(base + index);
        } else {
            current.setSortOrder(neighborSort);
            neighbor.setSortOrder(currentSort);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        current.setUpdatedAt(now);
        neighbor.setUpdatedAt(now);
        subjectMapper.updateById(current);
        subjectMapper.updateById(neighbor);
    }

    private void swapStageOrder(List<Stage> stages, int index, int target) {
        Stage current = stages.get(index);
        Stage neighbor = stages.get(target);
        int currentSort = current.getSortOrder() == null ? 0 : current.getSortOrder();
        int neighborSort = neighbor.getSortOrder() == null ? 0 : neighbor.getSortOrder();
        if (currentSort == neighborSort) {
            int base = 1;
            for (int i = 0; i < stages.size(); i++) {
                Stage item = stages.get(i);
                item.setSortOrder(base + i);
                item.setUpdatedAt(LocalDateTime.now(ZoneOffset.UTC));
                stageMapper.updateById(item);
            }
            current.setSortOrder(base + target);
            neighbor.setSortOrder(base + index);
        } else {
            current.setSortOrder(neighborSort);
            neighbor.setSortOrder(currentSort);
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        current.setUpdatedAt(now);
        neighbor.setUpdatedAt(now);
        stageMapper.updateById(current);
        stageMapper.updateById(neighbor);
    }

    private int indexOfSubject(List<Subject> subjects, Long id) {
        for (int i = 0; i < subjects.size(); i++) {
            if (subjects.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private int indexOfStage(List<Stage> stages, Long id) {
        for (int i = 0; i < stages.size(); i++) {
            if (stages.get(i).getId().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    private String themeColorOrDefault(String themeColor) {
        return themeColor == null || themeColor.isBlank() ? DEFAULT_THEME_COLOR : themeColor.trim();
    }

    private String iconOrDefault(String icon) {
        return icon == null || icon.isBlank() ? DEFAULT_STAGE_ICON : icon.trim();
    }
}

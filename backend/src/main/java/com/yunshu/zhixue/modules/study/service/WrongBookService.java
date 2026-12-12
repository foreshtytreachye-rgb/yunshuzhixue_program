package com.yunshu.zhixue.modules.study.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.question.dto.PortalPracticeQuestion;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionOption;
import com.yunshu.zhixue.modules.question.dto.PortalWrongBookQuestionView;
import com.yunshu.zhixue.modules.question.service.PortalQuestionService;
import com.yunshu.zhixue.modules.study.dto.PortalPracticeStartResponse;
import com.yunshu.zhixue.modules.study.dto.PortalWrongBookListItem;
import com.yunshu.zhixue.modules.study.dto.PortalWrongBookRedoRequest;
import com.yunshu.zhixue.modules.study.dto.PortalWrongBookStatsResponse;
import com.yunshu.zhixue.modules.study.dto.PortalWrongBookTopItem;
import com.yunshu.zhixue.modules.study.dto.WrongBookListRow;
import com.yunshu.zhixue.modules.study.dto.WrongBookStatRow;
import com.yunshu.zhixue.modules.study.dto.WrongBookTopRow;
import com.yunshu.zhixue.modules.study.entity.WrongQuestion;
import com.yunshu.zhixue.modules.study.mapper.WrongQuestionMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** 错题本（P-W01~P-W05）：统计、分页浏览、重做组卷、标记掌握、移除。 */
@Service
public class WrongBookService {

    private static final int STATUS_PENDING = 1;
    private static final int STATUS_MASTERED = 2;
    private static final int TOP_LIMIT = 3;
    private static final int MAX_REDO = 50;
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final WrongQuestionMapper wrongQuestionMapper;
    private final PortalQuestionService portalQuestionService;

    public WrongBookService(WrongQuestionMapper wrongQuestionMapper,
                            PortalQuestionService portalQuestionService) {
        this.wrongQuestionMapper = wrongQuestionMapper;
        this.portalQuestionService = portalQuestionService;
    }

    /* ---------------- P-W01 统计 ---------------- */

    public PortalWrongBookStatsResponse stats(Long studentId) {
        WrongBookStatRow row = wrongQuestionMapper.selectStats(studentId);
        long total = row == null ? 0 : longValue(row.getTotal());
        long pending = row == null ? 0 : longValue(row.getPendingCount());
        long mastered = row == null ? 0 : longValue(row.getMasteredCount());
        int masteryRate = total == 0 ? 0 : (int) Math.round(mastered * 100.0 / total);
        List<PortalWrongBookTopItem> top3 = wrongQuestionMapper
                .selectTopPending(studentId, TOP_LIMIT).stream()
                .map(this::toTopItem)
                .toList();
        return new PortalWrongBookStatsResponse(total, pending, mastered, masteryRate, top3);
    }

    private PortalWrongBookTopItem toTopItem(WrongBookTopRow row) {
        return new PortalWrongBookTopItem(row.getId(), row.getQuestionId(), row.getContent(),
                intValue(row.getErrorCount()));
    }

    /* ---------------- P-W02 列表 ---------------- */

    public PageResult<PortalWrongBookListItem> list(Long studentId, Integer status, Integer type,
                                                    Integer days, Long subjectId, String sort,
                                                    int page, int pageSize) {
        validateStatus(status);
        validateType(type);
        validateDays(days);
        validateSubjectId(subjectId);
        boolean sortCount = resolveSort(sort);

        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, 100);
        LocalDateTime since = days == null ? null : LocalDateTime.now(ZoneOffset.UTC).minusDays(days);
        IPage<WrongBookListRow> result = wrongQuestionMapper.selectPage(
                new Page<>(safePage, safeSize), studentId, status, type, since, subjectId, sortCount);

        List<Long> questionIds = result.getRecords().stream()
                .map(WrongBookListRow::getQuestionId)
                .distinct()
                .toList();
        Map<Long, PortalWrongBookQuestionView> views = new LinkedHashMap<>();
        for (PortalWrongBookQuestionView view : portalQuestionService.wrongBookQuestions(questionIds)) {
            views.put(view.id(), view);
        }
        List<PortalWrongBookListItem> list = result.getRecords().stream()
                .map(row -> toListItem(row, views.get(row.getQuestionId())))
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    private PortalWrongBookListItem toListItem(WrongBookListRow row, PortalWrongBookQuestionView view) {
        List<PortalQuestionOption> options = view == null ? List.of() : view.options();
        return new PortalWrongBookListItem(
                row.getId(),
                row.getQuestionId(),
                view == null ? null : view.type(),
                view == null ? null : view.difficulty(),
                view == null ? "题目已删除" : view.content(),
                view == null ? null : view.subjectId(),
                view == null ? null : view.subjectName(),
                view == null ? null : view.stageId(),
                view == null ? null : view.stageName(),
                options,
                view == null ? null : view.answer(),
                row.getLastAnswer(),
                view == null ? null : view.analysis(),
                intValue(row.getErrorCount()),
                intValue(row.getCorrectedCount()),
                intValue(row.getStatus()),
                toShanghai(row.getLastWrongAt()));
    }

    /* ---------------- P-W03 重做 ---------------- */

    public PortalPracticeStartResponse redoStart(Long studentId, PortalWrongBookRedoRequest request) {
        List<Long> ids = normalizeRedoIds(request);
        List<WrongQuestion> wrongRows = wrongQuestionMapper.selectActiveByIds(studentId, ids);
        if (wrongRows.size() != ids.size()) {
            throw new BusinessException(ErrorCode.WRONG_QUESTION_NOT_FOUND, "错题不存在或已移除");
        }
        Map<Long, WrongQuestion> wrongById = new LinkedHashMap<>();
        for (WrongQuestion wrong : wrongRows) {
            wrongById.put(wrong.getId(), wrong);
        }

        List<Long> questionIds = ids.stream()
                .map(id -> wrongById.get(id).getQuestionId())
                .toList();
        Map<Long, PortalPracticeQuestion> questionById = new LinkedHashMap<>();
        for (PortalPracticeQuestion question : portalQuestionService.practiceQuestionsByIds(questionIds)) {
            questionById.put(question.id(), question);
        }
        List<PortalPracticeQuestion> questions = new ArrayList<>();
        for (Long id : ids) {
            PortalPracticeQuestion question = questionById.get(wrongById.get(id).getQuestionId());
            if (question != null) {
                questions.add(question);
            }
        }
        if (questions.isEmpty()) {
            throw new BusinessException(ErrorCode.QUESTION_POOL_INSUFFICIENT, "没有可重做的题目");
        }
        // practiceId 仅用于前端衔接本次作答，服务端不持久化
        return new PortalPracticeStartResponse(UUID.randomUUID().toString(), "错题重做", questions);
    }

    private List<Long> normalizeRedoIds(PortalWrongBookRedoRequest request) {
        if (request == null || request.ids() == null || request.ids().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "请选择要重做的错题");
        }
        LinkedHashSet<Long> unique = new LinkedHashSet<>();
        for (Long id : request.ids()) {
            if (id == null || id <= 0) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "错题 id 不合法");
            }
            unique.add(id);
        }
        if (unique.size() > MAX_REDO) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "单次最多重做 50 题");
        }
        return new ArrayList<>(unique);
    }

    /* ---------------- P-W04 标记已掌握 ---------------- */

    @Transactional
    public void markMastered(Long studentId, Long id) {
        WrongQuestion wrong = requireOwned(studentId, id);
        if (Objects.equals(wrong.getStatus(), STATUS_MASTERED)) {
            throw new BusinessException(ErrorCode.WRONG_QUESTION_NOT_FOUND, "该错题已掌握");
        }
        int updated = wrongQuestionMapper.markMastered(id, studentId, LocalDateTime.now(ZoneOffset.UTC));
        if (updated == 0) {
            throw new BusinessException(ErrorCode.WRONG_QUESTION_NOT_FOUND, "错题不存在或已移除");
        }
    }

    /* ---------------- P-W05 移除错题 ---------------- */

    @Transactional
    public void remove(Long studentId, Long id) {
        requireOwned(studentId, id);
        int updated = wrongQuestionMapper.markDeleted(id, studentId, LocalDateTime.now(ZoneOffset.UTC));
        if (updated == 0) {
            throw new BusinessException(ErrorCode.WRONG_QUESTION_NOT_FOUND, "错题不存在或已移除");
        }
    }

    private WrongQuestion requireOwned(Long studentId, Long id) {
        if (id == null || id <= 0) {
            throw new BusinessException(ErrorCode.WRONG_QUESTION_NOT_FOUND, "错题不存在或已移除");
        }
        WrongQuestion wrong = wrongQuestionMapper.selectById(id);
        if (wrong == null || !Objects.equals(wrong.getStudentId(), studentId)) {
            throw new BusinessException(ErrorCode.WRONG_QUESTION_NOT_FOUND, "错题不存在或已移除");
        }
        return wrong;
    }

    /* ---------------- 校验与转换 ---------------- */

    private void validateStatus(Integer status) {
        if (status != null && status != STATUS_PENDING && status != STATUS_MASTERED) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "错题状态不合法");
        }
    }

    private void validateType(Integer type) {
        if (type != null && (type < 1 || type > 4)) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "题型不合法");
        }
    }

    private void validateDays(Integer days) {
        if (days != null && days != 7 && days != 30) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "时间筛选仅支持 7 天或 30 天");
        }
    }

    private void validateSubjectId(Long subjectId) {
        if (subjectId != null && subjectId <= 0) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "学科 id 不合法");
        }
    }

    private boolean resolveSort(String sort) {
        if (sort == null || sort.isBlank() || "recent".equals(sort)) {
            return false;
        }
        if ("count".equals(sort)) {
            return true;
        }
        throw new BusinessException(ErrorCode.PARAM_INVALID, "排序方式不合法");
    }

    private LocalDateTime toShanghai(LocalDateTime utc) {
        if (utc == null) {
            return null;
        }
        return utc.atZone(ZoneOffset.UTC).withZoneSameInstant(SHANGHAI).toLocalDateTime();
    }

    private long longValue(Long value) {
        return value == null ? 0 : value;
    }

    private int intValue(Integer value) {
        return value == null ? 0 : value;
    }
}

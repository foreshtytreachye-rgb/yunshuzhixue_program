package com.yunshu.zhixue.modules.stats.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.yunshu.zhixue.common.constant.AppConstants;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.response.PageResult;
import com.yunshu.zhixue.modules.stats.dto.DailyCountRow;
import com.yunshu.zhixue.modules.stats.dto.DashboardOverviewResponse;
import com.yunshu.zhixue.modules.stats.dto.DashboardOverviewRow;
import com.yunshu.zhixue.modules.stats.dto.QuestionDistributionItem;
import com.yunshu.zhixue.modules.stats.dto.QuestionDistributionResponse;
import com.yunshu.zhixue.modules.stats.dto.RecentActivityResponse;
import com.yunshu.zhixue.modules.stats.dto.RecentActivityRow;
import com.yunshu.zhixue.modules.stats.dto.SubjectQuestionCountRow;
import com.yunshu.zhixue.modules.stats.dto.UserGrowthPoint;
import com.yunshu.zhixue.modules.stats.dto.UserGrowthResponse;
import com.yunshu.zhixue.modules.stats.mapper.DashboardMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * 数据看板聚合服务（A-D01~A-D04）。
 *
 * <p>看板指标、趋势与学科分布按 D22 缓存 5 分钟；最近活动为强实时，不缓存。
 * 统计只排除逻辑删除记录，面试次数额外过滤已删除学员（03 §6）。</p>
 */
@Service
public class DashboardService {

    private static final Logger log = LoggerFactory.getLogger(DashboardService.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final ZoneOffset UTC = ZoneOffset.UTC;
    private static final Duration CACHE_TTL = Duration.ofMinutes(5);
    private static final String KEY_OVERVIEW = "dashboard:overview";
    private static final String KEY_QUESTION_DISTRIBUTION = "dashboard:question-distribution";
    private static final String KEY_USER_GROWTH_PREFIX = "dashboard:user-growth:";
    private static final TypeReference<DashboardOverviewResponse> OVERVIEW_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<QuestionDistributionResponse> DISTRIBUTION_TYPE =
            new TypeReference<>() {
            };
    private static final TypeReference<UserGrowthResponse> USER_GROWTH_TYPE = new TypeReference<>() {
    };

    private final DashboardMapper dashboardMapper;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public DashboardService(DashboardMapper dashboardMapper, StringRedisTemplate redis,
                            ObjectMapper objectMapper) {
        this.dashboardMapper = dashboardMapper;
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    /* ---------------- A-D01 统计卡 ---------------- */

    public DashboardOverviewResponse overview() {
        return cached(KEY_OVERVIEW, OVERVIEW_TYPE, this::loadOverview);
    }

    private DashboardOverviewResponse loadOverview() {
        LocalDate today = LocalDate.now(SHANGHAI);
        LocalDateTime subjectSince = toUtcStart(today.minusDays(29));
        LocalDateTime weekStart = toUtcStart(
                today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)));
        LocalDateTime sevenDaysAgo = toUtcStart(today.minusDays(6));
        LocalDateTime fourteenDaysAgo = toUtcStart(today.minusDays(13));

        DashboardOverviewRow row = dashboardMapper.selectOverview(
                subjectSince, weekStart, sevenDaysAgo, fourteenDaysAgo);

        long last7Days = valueOrZero(row == null ? null : row.getInterviewLast7Days());
        long previous7Days = valueOrZero(row == null ? null : row.getInterviewPrevious7Days());
        Double growthRate = previous7Days == 0
                ? null
                : Math.round((last7Days - previous7Days) * 1000.0 / previous7Days) / 10.0;

        return new DashboardOverviewResponse(
                valueOrZero(row == null ? null : row.getSubjectCount()),
                valueOrZero(row == null ? null : row.getSubjectAddedLast30Days()),
                valueOrZero(row == null ? null : row.getQuestionCount()),
                valueOrZero(row == null ? null : row.getQuestionAddedThisWeek()),
                valueOrZero(row == null ? null : row.getStudentCount()),
                valueOrZero(row == null ? null : row.getStudentAddedLast7Days()),
                valueOrZero(row == null ? null : row.getInterviewCount()),
                growthRate);
    }

    /* ---------------- A-D02 用户增长趋势 ---------------- */

    public UserGrowthResponse userGrowth(int range) {
        if (range != 7 && range != 30 && range != 90) {
            throw new BusinessException(ErrorCode.PARAM_INVALID, "range 仅支持 7 / 30 / 90");
        }
        return cached(KEY_USER_GROWTH_PREFIX + range, USER_GROWTH_TYPE,
                () -> loadUserGrowth(range));
    }

    private UserGrowthResponse loadUserGrowth(int range) {
        LocalDate today = LocalDate.now(SHANGHAI);
        LocalDate startDate = today.minusDays(range - 1L);
        LocalDateTime start = toUtcStart(startDate);
        LocalDateTime end = toUtcStart(today.plusDays(1));

        Map<LocalDate, Long> counts = dashboardMapper.selectDailyRegistrations(start, end).stream()
                .collect(Collectors.toMap(DailyCountRow::getDay,
                        row -> valueOrZero(row.getRegisterCount())));

        List<UserGrowthPoint> points = new ArrayList<>(range);
        for (int i = 0; i < range; i++) {
            LocalDate date = startDate.plusDays(i);
            points.add(new UserGrowthPoint(date, counts.getOrDefault(date, 0L)));
        }
        return new UserGrowthResponse(range, points);
    }

    /* ---------------- A-D03 题目学科分布 ---------------- */

    public QuestionDistributionResponse questionDistribution() {
        return cached(KEY_QUESTION_DISTRIBUTION, DISTRIBUTION_TYPE,
                this::loadQuestionDistribution);
    }

    private QuestionDistributionResponse loadQuestionDistribution() {
        List<QuestionDistributionItem> items = dashboardMapper.selectQuestionDistribution().stream()
                .map(this::toDistributionItem)
                .toList();
        long total = items.stream().mapToLong(QuestionDistributionItem::questionCount).sum();
        return new QuestionDistributionResponse(total, items);
    }

    private QuestionDistributionItem toDistributionItem(SubjectQuestionCountRow row) {
        return new QuestionDistributionItem(
                row.getSubjectId(),
                row.getSubjectName(),
                row.getThemeColor(),
                valueOrZero(row.getQuestionCount()));
    }

    /* ---------------- A-D04 最近活动 ---------------- */

    public PageResult<RecentActivityResponse> recentActivities(int page, int pageSize) {
        int safePage = Math.max(page, 1);
        int safeSize = pageSize <= 0 ? 10 : Math.min(pageSize, AppConstants.MAX_PAGE_SIZE);
        IPage<RecentActivityRow> result =
                dashboardMapper.selectRecentActivities(new Page<>(safePage, safeSize));
        List<RecentActivityResponse> list = result.getRecords().stream()
                .map(row -> new RecentActivityResponse(
                        row.getId(),
                        row.getUsername(),
                        row.getAction(),
                        row.getTargetType(),
                        row.getTargetName(),
                        toShanghai(row.getCreatedAt())))
                .toList();
        return new PageResult<>(list, result.getTotal(), safePage, safeSize);
    }

    /* ---------------- 缓存与时间 ---------------- */

    /** Redis 不可用或序列化失败时退化为直查，不阻断看板展示。 */
    private <T> T cached(String key, TypeReference<T> type, Supplier<T> loader) {
        try {
            String json = redis.opsForValue().get(key);
            if (json != null && !json.isBlank()) {
                return objectMapper.readValue(json, type);
            }
        } catch (Exception ex) {
            log.warn("读取看板缓存失败，key={}", key, ex);
        }

        T value = loader.get();
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(value), CACHE_TTL);
        } catch (Exception ex) {
            log.warn("写入看板缓存失败，key={}", key, ex);
        }
        return value;
    }

    /** Asia/Shanghai 日界 → UTC，用于与 UTC 存储的业务时间比较。 */
    private LocalDateTime toUtcStart(LocalDate date) {
        return date.atStartOfDay(SHANGHAI).withZoneSameInstant(UTC).toLocalDateTime();
    }

    /** UTC 存储 → Asia/Shanghai 展示。 */
    private LocalDateTime toShanghai(LocalDateTime utc) {
        if (utc == null) {
            return null;
        }
        return utc.atZone(UTC).withZoneSameInstant(SHANGHAI).toLocalDateTime();
    }

    private long valueOrZero(Long value) {
        return value == null ? 0L : value;
    }
}

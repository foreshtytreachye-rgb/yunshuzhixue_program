package com.yunshu.zhixue.modules.stats.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.modules.stats.dto.DailyCountRow;
import com.yunshu.zhixue.modules.stats.dto.DashboardOverviewRow;
import com.yunshu.zhixue.modules.stats.dto.RecentActivityRow;
import com.yunshu.zhixue.modules.stats.dto.SubjectQuestionCountRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/** 数据看板聚合查询（A-D01~A-D04）。 */
@Mapper
public interface DashboardMapper {

    /**
     * A-D01 统计卡一次性聚合，避免多次往返。
     *
     * <p>面试次数按 03 §6 口径过滤已删除学员；题目/学科/学员计数只排除逻辑删除记录，
     * 与学科管理统计卡的宽口径保持一致。</p>
     */
    @Select("""
            SELECT
              (SELECT COUNT(*) FROM subject WHERE delete_flag = 0) AS subject_count,
              (SELECT COUNT(*) FROM subject
                WHERE delete_flag = 0 AND created_at >= #{subjectSince}) AS subject_added_last30_days,
              (SELECT COUNT(*) FROM question WHERE delete_flag = 0) AS question_count,
              (SELECT COUNT(*) FROM question
                WHERE delete_flag = 0 AND created_at >= #{weekStart}) AS question_added_this_week,
              (SELECT COUNT(*) FROM student WHERE delete_flag = 0) AS student_count,
              (SELECT COUNT(*) FROM student
                WHERE delete_flag = 0 AND created_at >= #{sevenDaysAgo}) AS student_added_last7_days,
              (SELECT COUNT(*)
                 FROM interview_record ir
                 JOIN student s ON s.id = ir.student_id AND s.delete_flag = 0
                WHERE ir.delete_flag = 0) AS interview_count,
              (SELECT COUNT(*)
                 FROM interview_record ir
                 JOIN student s ON s.id = ir.student_id AND s.delete_flag = 0
                WHERE ir.delete_flag = 0
                  AND ir.created_at >= #{sevenDaysAgo}) AS interview_last7_days,
              (SELECT COUNT(*)
                 FROM interview_record ir
                 JOIN student s ON s.id = ir.student_id AND s.delete_flag = 0
                WHERE ir.delete_flag = 0
                  AND ir.created_at >= #{fourteenDaysAgo}
                  AND ir.created_at < #{sevenDaysAgo}) AS interview_previous7_days
            """)
    DashboardOverviewRow selectOverview(@Param("subjectSince") LocalDateTime subjectSince,
                                        @Param("weekStart") LocalDateTime weekStart,
                                        @Param("sevenDaysAgo") LocalDateTime sevenDaysAgo,
                                        @Param("fourteenDaysAgo") LocalDateTime fourteenDaysAgo);

    /** A-D02 按 Asia/Shanghai 自然日聚合注册数。 */
    @Select("""
            SELECT DATE(DATE_ADD(created_at, INTERVAL 8 HOUR)) AS day,
                   COUNT(*) AS register_count
              FROM student
             WHERE delete_flag = 0
               AND created_at >= #{start}
               AND created_at < #{end}
             GROUP BY day
             ORDER BY day
            """)
    List<DailyCountRow> selectDailyRegistrations(@Param("start") LocalDateTime start,
                                                 @Param("end") LocalDateTime end);

    /** A-D03 题目学科分布；含题目数为 0 的学科，按学科排序号返回。 */
    @Select("""
            SELECT s.id AS subject_id,
                   s.name AS subject_name,
                   s.theme_color AS theme_color,
                   COUNT(q.id) AS question_count
              FROM subject s
              LEFT JOIN stage st ON st.subject_id = s.id AND st.delete_flag = 0
              LEFT JOIN question q ON q.stage_id = st.id AND q.delete_flag = 0
             WHERE s.delete_flag = 0
             GROUP BY s.id, s.name, s.theme_color, s.sort_order
             ORDER BY s.sort_order ASC, s.id ASC
            """)
    List<SubjectQuestionCountRow> selectQuestionDistribution();

    /** A-D04 最近活动（operation_log 无逻辑删除，实时读取不缓存）。 */
    @Select("""
            SELECT id, username, action, target_type, target_name, created_at
              FROM operation_log
             ORDER BY created_at DESC, id DESC
            """)
    IPage<RecentActivityRow> selectRecentActivities(Page<?> page);
}

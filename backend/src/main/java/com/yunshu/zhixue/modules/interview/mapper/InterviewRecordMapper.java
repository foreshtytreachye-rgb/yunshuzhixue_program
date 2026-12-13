package com.yunshu.zhixue.modules.interview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.modules.interview.dto.InterviewRecordRow;
import com.yunshu.zhixue.modules.interview.dto.InterviewStatsRow;
import com.yunshu.zhixue.modules.interview.entity.InterviewRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Mapper
public interface InterviewRecordMapper extends BaseMapper<InterviewRecord> {

    /** P-I07 列表：同时带出报告 id，供记录页直接打开报告。 */
    @Select("""
            SELECT r.id, r.subject_id, s.name AS subject_name, r.difficulty, r.question_count,
                   r.overall_score, r.total_duration, r.completed_at, rp.id AS report_id
              FROM interview_record r
              LEFT JOIN subject s ON s.id = r.subject_id
              LEFT JOIN interview_report rp ON rp.interview_record_id = r.id AND rp.delete_flag = 0
             WHERE r.student_id = #{studentId} AND r.delete_flag = 0
             ORDER BY r.completed_at DESC, r.id DESC
            """)
    IPage<InterviewRecordRow> selectPageWithSubject(Page<?> page,
                                                     @Param("studentId") Long studentId);

    @Select("""
            SELECT COUNT(*) AS total,
                   AVG(overall_score) AS avg_score,
                   MAX(overall_score) AS max_score,
                   COALESCE(SUM(total_duration), 0) AS total_duration
              FROM interview_record
             WHERE student_id = #{studentId} AND delete_flag = 0
            """)
    InterviewStatsRow selectStats(@Param("studentId") Long studentId);

    /** 报告趋势：同学科时间上一条（D4-29）。 */
    @Select("""
            SELECT overall_score
              FROM interview_record
             WHERE student_id = #{studentId} AND subject_id = #{subjectId}
               AND delete_flag = 0 AND overall_score IS NOT NULL
               AND (completed_at < #{completedAt}
                    OR (completed_at = #{completedAt} AND id < #{id}))
             ORDER BY completed_at DESC, id DESC
             LIMIT 1
            """)
    BigDecimal selectPreviousOverall(@Param("studentId") Long studentId,
                                     @Param("subjectId") Long subjectId,
                                     @Param("completedAt") LocalDateTime completedAt,
                                     @Param("id") Long id);
}

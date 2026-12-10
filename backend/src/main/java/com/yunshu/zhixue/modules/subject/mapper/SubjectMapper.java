package com.yunshu.zhixue.modules.subject.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.subject.dto.SubjectStatRow;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface SubjectMapper extends BaseMapper<Subject> {

    @Select("SELECT COUNT(*) FROM subject WHERE delete_flag = 0")
    long countSubjects();

    @Select("""
            SELECT COUNT(DISTINCT s.id)
            FROM subject s
            JOIN stage st ON st.subject_id = s.id AND st.delete_flag = 0
            WHERE s.delete_flag = 0
            """)
    long countSubjectsWithStages();

    @Select("SELECT COUNT(*) FROM stage WHERE delete_flag = 0")
    long countStages();

    @Select("SELECT COUNT(*) FROM question WHERE delete_flag = 0")
    long countQuestions();

    /** 学科卡片的课程数 / 路线数 / 题目数，一次查询聚合。 */
    @Select("""
            SELECT s.id AS subject_id,
                   (SELECT COUNT(DISTINCT c.id)
                      FROM course c
                     WHERE c.delete_flag = 0
                       AND (c.subject_id = s.id
                            OR EXISTS (SELECT 1
                                         FROM course_subject cs
                                        WHERE cs.course_id = c.id
                                          AND cs.subject_id = s.id
                                          AND cs.delete_flag = 0))) AS course_count,
                   (SELECT COUNT(*)
                      FROM learning_route r
                     WHERE r.subject_id = s.id
                       AND r.delete_flag = 0) AS route_count,
                   (SELECT COUNT(*)
                      FROM question q
                      JOIN stage st ON st.id = q.stage_id
                     WHERE st.subject_id = s.id
                       AND st.delete_flag = 0
                       AND q.delete_flag = 0) AS question_count
              FROM subject s
             WHERE s.delete_flag = 0
            """)
    List<SubjectStatRow> selectStats();

    @Select("SELECT COUNT(*) FROM stage WHERE subject_id = #{subjectId} AND delete_flag = 0")
    long countStagesBySubject(@Param("subjectId") Long subjectId);

    @Select("""
            SELECT COUNT(*)
              FROM question q
              JOIN stage st ON st.id = q.stage_id
             WHERE st.subject_id = #{subjectId}
               AND st.delete_flag = 0
               AND q.delete_flag = 0
            """)
    long countQuestionsBySubject(@Param("subjectId") Long subjectId);

    @Select("""
            SELECT COUNT(DISTINCT c.id)
              FROM course c
             WHERE c.delete_flag = 0
               AND (c.subject_id = #{subjectId}
                    OR EXISTS (SELECT 1
                                 FROM course_subject cs
                                WHERE cs.course_id = c.id
                                  AND cs.subject_id = #{subjectId}
                                  AND cs.delete_flag = 0))
            """)
    long countCoursesBySubject(@Param("subjectId") Long subjectId);

    @Select("SELECT COUNT(*) FROM learning_route WHERE subject_id = #{subjectId} AND delete_flag = 0")
    long countRoutesBySubject(@Param("subjectId") Long subjectId);

    /** 操作日志用：不过滤逻辑删除，删除后仍能取到名称。 */
    @Select("SELECT name FROM subject WHERE id = #{id}")
    String selectNameIncludingDeleted(@Param("id") Long id);
}

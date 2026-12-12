package com.yunshu.zhixue.modules.study.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.modules.study.dto.WrongBookListRow;
import com.yunshu.zhixue.modules.study.dto.WrongBookStatRow;
import com.yunshu.zhixue.modules.study.dto.WrongBookTopRow;
import com.yunshu.zhixue.modules.study.entity.WrongQuestion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface WrongQuestionMapper extends BaseMapper<WrongQuestion> {

    /**
     * 唯一键含逻辑删除占位：查询/恢复必须包含已删除行，避免重复插入撞 uk_wrong_question。
     */
    @Select("""
            <script>
            SELECT * FROM wrong_question
             WHERE student_id = #{studentId} AND question_id IN
               <foreach collection="questionIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<WrongQuestion> selectAnyByQuestionIds(@Param("studentId") Long studentId,
                                               @Param("questionIds") List<Long> questionIds);

    @Select("""
            SELECT * FROM wrong_question
             WHERE student_id = #{studentId} AND question_id = #{questionId}
             LIMIT 1
            """)
    WrongQuestion selectAny(@Param("studentId") Long studentId,
                            @Param("questionId") Long questionId);

    /** 错题重做候选：待复习错题，最近答错优先。 */
    @Select("""
            SELECT question_id FROM wrong_question
             WHERE student_id = #{studentId} AND status = 1 AND delete_flag = 0
             ORDER BY last_wrong_at DESC, id DESC
             LIMIT #{limit}
            """)
    List<Long> selectPendingQuestionIds(@Param("studentId") Long studentId,
                                        @Param("limit") int limit);

    /** 答错：错误次数 +1、连续答对归零、已掌握回退待复习；已删除行恢复复用。 */
    @Update("""
            UPDATE wrong_question
               SET delete_flag = 0, error_count = error_count + 1, corrected_count = 0,
                   status = 1, last_wrong_at = #{now}, last_answer = #{lastAnswer},
                   updated_at = #{now}
             WHERE id = #{id}
            """)
    int updateOnWrong(@Param("id") Long id,
                      @Param("now") LocalDateTime now,
                      @Param("lastAnswer") String lastAnswer);

    /** 答对：连续答对 +1（上限 3），累计 3 次自动置已掌握；仅作用于未删除错题。 */
    @Update("""
            UPDATE wrong_question
               SET status = CASE WHEN corrected_count + 1 >= 3 THEN 2 ELSE status END,
                   corrected_count = LEAST(3, corrected_count + 1),
                   updated_at = #{now}
             WHERE id = #{id} AND delete_flag = 0
            """)
    int creditCorrect(@Param("id") Long id, @Param("now") LocalDateTime now);

    /* ---------------- P-W01 ~ P-W05 错题本 ---------------- */

    @Select("""
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(status = 1), 0) AS pending_count,
                   COALESCE(SUM(status = 2), 0) AS mastered_count
              FROM wrong_question
             WHERE student_id = #{studentId} AND delete_flag = 0
            """)
    WrongBookStatRow selectStats(@Param("studentId") Long studentId);

    @Select("""
            SELECT w.id, w.question_id, w.error_count, q.content
              FROM wrong_question w
              JOIN question q ON q.id = w.question_id
             WHERE w.student_id = #{studentId} AND w.status = 1 AND w.delete_flag = 0
             ORDER BY w.error_count DESC, w.last_wrong_at DESC, w.id DESC
             LIMIT #{limit}
            """)
    List<WrongBookTopRow> selectTopPending(@Param("studentId") Long studentId,
                                           @Param("limit") int limit);

    @Select("""
            <script>
            SELECT w.id, w.question_id, w.error_count, w.corrected_count, w.status,
                   w.last_wrong_at, w.last_answer
              FROM wrong_question w
              JOIN question q ON q.id = w.question_id
              JOIN stage st ON st.id = q.stage_id
              JOIN subject s ON s.id = st.subject_id
             WHERE w.student_id = #{studentId} AND w.delete_flag = 0
            <if test="status != null"> AND w.status = #{status}</if>
            <if test="type != null"> AND q.type = #{type}</if>
            <if test="since != null"> AND w.last_wrong_at &gt;= #{since}</if>
            <if test="subjectId != null"> AND s.id = #{subjectId}</if>
            <choose>
                <when test="sortCount"> ORDER BY w.error_count DESC, w.last_wrong_at DESC, w.id DESC </when>
                <otherwise> ORDER BY w.last_wrong_at DESC, w.id DESC </otherwise>
            </choose>
            </script>
            """)
    IPage<WrongBookListRow> selectPage(Page<?> page,
                                       @Param("studentId") Long studentId,
                                       @Param("status") Integer status,
                                       @Param("type") Integer type,
                                       @Param("since") LocalDateTime since,
                                       @Param("subjectId") Long subjectId,
                                       @Param("sortCount") boolean sortCount);

    /** 重做取数：ids 为 wrong_question.id，包含已掌握项。 */
    @Select("""
            <script>
            SELECT * FROM wrong_question
             WHERE student_id = #{studentId} AND delete_flag = 0
               AND id IN
               <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<WrongQuestion> selectActiveByIds(@Param("studentId") Long studentId,
                                          @Param("ids") List<Long> ids);

    /** 手动标记已掌握：仅待复习项，纠正进度补到 3/3。 */
    @Update("""
            UPDATE wrong_question
               SET status = 2, corrected_count = 3, updated_at = #{now}
             WHERE id = #{id} AND student_id = #{studentId}
               AND delete_flag = 0 AND status = 1
            """)
    int markMastered(@Param("id") Long id,
                     @Param("studentId") Long studentId,
                     @Param("now") LocalDateTime now);

    /** 移除错题：逻辑删除，不删除题目本身。 */
    @Update("""
            UPDATE wrong_question
               SET delete_flag = 1, updated_at = #{now}
             WHERE id = #{id} AND student_id = #{studentId} AND delete_flag = 0
            """)
    int markDeleted(@Param("id") Long id,
                    @Param("studentId") Long studentId,
                    @Param("now") LocalDateTime now);
}

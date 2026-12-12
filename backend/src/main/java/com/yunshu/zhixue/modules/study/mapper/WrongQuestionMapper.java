package com.yunshu.zhixue.modules.study.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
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
}

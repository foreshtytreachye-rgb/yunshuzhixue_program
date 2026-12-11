package com.yunshu.zhixue.modules.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.question.entity.QuestionOption;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface QuestionOptionMapper extends BaseMapper<QuestionOption> {

    @Select("""
            SELECT id, question_id, option_key, option_text, is_correct, sort_order,
                   created_at, updated_at, delete_flag
              FROM question_option
             WHERE question_id = #{questionId} AND delete_flag = 0
             ORDER BY sort_order, option_key
            """)
    List<QuestionOption> selectActiveByQuestionId(@Param("questionId") Long questionId);

    @Select("""
            SELECT id, question_id, option_key, option_text, is_correct, sort_order,
                   created_at, updated_at, delete_flag
              FROM question_option
             WHERE question_id = #{questionId}
            """)
    List<QuestionOption> selectAllByQuestionIncludingDeleted(@Param("questionId") Long questionId);

    @Select("""
            <script>
            SELECT id, question_id, option_key, option_text, is_correct, sort_order,
                   created_at, updated_at, delete_flag
              FROM question_option
             WHERE delete_flag = 0
               AND question_id IN
               <foreach collection="questionIds" item="id" open="(" separator="," close=")">#{id}</foreach>
             ORDER BY question_id, sort_order, option_key
            </script>
            """)
    List<QuestionOption> selectActiveByQuestionIds(@Param("questionIds") List<Long> questionIds);

    /** 选项差量对齐：命中行更新并恢复（uk_question_option 不含 delete_flag）。 */
    @Update("""
            UPDATE question_option
               SET option_text = #{optionText}, is_correct = #{isCorrect},
                   sort_order = #{sortOrder}, delete_flag = 0, updated_at = #{updatedAt}
             WHERE id = #{id}
            """)
    int restore(@Param("id") Long id,
                @Param("optionText") String optionText,
                @Param("isCorrect") Integer isCorrect,
                @Param("sortOrder") Integer sortOrder,
                @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE question_option SET delete_flag = 1, updated_at = #{updatedAt} WHERE id = #{id}")
    int markDeleted(@Param("id") Long id, @Param("updatedAt") LocalDateTime updatedAt);
}

package com.yunshu.zhixue.modules.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.modules.question.dto.QuestionPracticeStatRow;
import com.yunshu.zhixue.modules.question.dto.QuestionRow;
import com.yunshu.zhixue.modules.question.dto.QuestionStageDictRow;
import com.yunshu.zhixue.modules.question.dto.QuestionStatRow;
import com.yunshu.zhixue.modules.question.entity.Question;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface QuestionMapper extends BaseMapper<Question> {

    @Select("""
            SELECT COUNT(*) AS total,
                   COALESCE(SUM(status = 1), 0) AS published,
                   COALESCE(SUM(status = 3), 0) AS pending,
                   COALESCE(SUM(type = 1), 0) AS single,
                   COALESCE(SUM(type = 2), 0) AS multiple,
                   COALESCE(SUM(type = 3), 0) AS judge,
                   COALESCE(SUM(type = 4), 0) AS short_answer
              FROM question
             WHERE delete_flag = 0
            """)
    QuestionStatRow selectStats();

    /** 阶段字典：按学科分组，无阶段的学科不返回（A-Q01）。 */
    @Select("""
            SELECT s.id AS subject_id, s.name AS subject_name,
                   st.id AS stage_id, st.name AS stage_name
              FROM subject s
              JOIN stage st ON st.subject_id = s.id AND st.delete_flag = 0
             WHERE s.delete_flag = 0
             ORDER BY s.sort_order, s.id, st.sort_order, st.id
            """)
    List<QuestionStageDictRow> selectStageDict();

    @Select("""
            <script>
            SELECT q.id, q.content, q.answer, q.analysis, q.tags, q.type, q.difficulty, q.status, q.created_at,
                   st.id AS stage_id, st.name AS stage_name,
                   s.id AS subject_id, s.name AS subject_name
              FROM question q
              JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0
              JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0
             WHERE q.delete_flag = 0
            <if test="keyword != null and keyword != ''">
               AND (q.content LIKE CONCAT('%', #{keyword}, '%')
                    OR q.tags LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="subjectId != null"> AND s.id = #{subjectId}</if>
            <if test="stageId != null"> AND st.id = #{stageId}</if>
            <if test="type != null"> AND q.type = #{type}</if>
            <if test="difficulty != null"> AND q.difficulty = #{difficulty}</if>
            <if test="status != null"> AND q.status = #{status}</if>
             ORDER BY q.created_at DESC, q.id DESC
            </script>
            """)
    IPage<QuestionRow> selectPageWithStage(Page<?> page,
                                           @Param("keyword") String keyword,
                                           @Param("subjectId") Long subjectId,
                                           @Param("stageId") Long stageId,
                                           @Param("type") Integer type,
                                           @Param("difficulty") Integer difficulty,
                                           @Param("status") Integer status);

    /**
     * 导出查询：分页插件全站 maxLimit=100，导出需独立查询（上限 1 万行，多取 1 行用于判断超限）。
     */
    @Select("""
            <script>
            SELECT q.id, q.content, q.answer, q.analysis, q.tags, q.type, q.difficulty, q.status, q.created_at,
                   st.id AS stage_id, st.name AS stage_name,
                   s.id AS subject_id, s.name AS subject_name
              FROM question q
              JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0
              JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0
             WHERE q.delete_flag = 0
            <if test="keyword != null and keyword != ''">
               AND (q.content LIKE CONCAT('%', #{keyword}, '%')
                    OR q.tags LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="subjectId != null"> AND s.id = #{subjectId}</if>
            <if test="stageId != null"> AND st.id = #{stageId}</if>
            <if test="type != null"> AND q.type = #{type}</if>
            <if test="difficulty != null"> AND q.difficulty = #{difficulty}</if>
            <if test="status != null"> AND q.status = #{status}</if>
             ORDER BY q.created_at DESC, q.id DESC
             LIMIT 10001
            </script>
            """)
    List<QuestionRow> selectForExport(@Param("keyword") String keyword,
                                      @Param("subjectId") Long subjectId,
                                      @Param("stageId") Long stageId,
                                      @Param("type") Integer type,
                                      @Param("difficulty") Integer difficulty,
                                      @Param("status") Integer status);

    @Select("""
            SELECT COUNT(*) AS done_count,
                   COALESCE(SUM(is_correct), 0) AS correct_count
              FROM practice_record
             WHERE question_id = #{questionId} AND delete_flag = 0
            """)
    QuestionPracticeStatRow selectPracticeStat(@Param("questionId") Long questionId);

    /** 操作日志用：不过滤逻辑删除，返回题干（调用方截断）。 */
    @Select("SELECT LEFT(content, 80) FROM question WHERE id = #{id}")
    String selectContentIncludingDeleted(@Param("id") Long id);
}

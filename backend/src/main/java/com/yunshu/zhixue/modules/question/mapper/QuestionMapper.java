package com.yunshu.zhixue.modules.question.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.modules.question.dto.PortalGradingQuestionRow;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionRow;
import com.yunshu.zhixue.modules.question.dto.PortalQuestionStatRow;
import com.yunshu.zhixue.modules.question.dto.PortalStageRow;
import com.yunshu.zhixue.modules.question.dto.PortalSubjectRow;
import com.yunshu.zhixue.modules.question.dto.PortalWrongBookQuestionRow;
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

    /** 批量操作筛选范围计数（A-Q10/A-Q16）：状态由操作强制指定。 */
    @Select("""
            <script>
            SELECT COUNT(*)
              FROM question q
              JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0
              JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0
             WHERE q.delete_flag = 0
               AND q.status = #{status}
            <if test="keyword != null and keyword != ''">
               AND (q.content LIKE CONCAT('%', #{keyword}, '%')
                    OR q.tags LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="subjectId != null"> AND s.id = #{subjectId}</if>
            <if test="stageId != null"> AND st.id = #{stageId}</if>
            <if test="type != null"> AND q.type = #{type}</if>
            <if test="difficulty != null"> AND q.difficulty = #{difficulty}</if>
            </script>
            """)
    long countByScope(@Param("keyword") String keyword,
                      @Param("subjectId") Long subjectId,
                      @Param("stageId") Long stageId,
                      @Param("type") Integer type,
                      @Param("difficulty") Integer difficulty,
                      @Param("status") Integer status);

    /** 批量操作筛选范围取 ID（上限由调用方控制）。 */
    @Select("""
            <script>
            SELECT q.id
              FROM question q
              JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0
              JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0
             WHERE q.delete_flag = 0
               AND q.status = #{status}
            <if test="keyword != null and keyword != ''">
               AND (q.content LIKE CONCAT('%', #{keyword}, '%')
                    OR q.tags LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="subjectId != null"> AND s.id = #{subjectId}</if>
            <if test="stageId != null"> AND st.id = #{stageId}</if>
            <if test="type != null"> AND q.type = #{type}</if>
            <if test="difficulty != null"> AND q.difficulty = #{difficulty}</if>
             ORDER BY q.id
             LIMIT #{limit}
            </script>
            """)
    List<Long> selectIdsByScope(@Param("keyword") String keyword,
                                @Param("subjectId") Long subjectId,
                                @Param("stageId") Long stageId,
                                @Param("type") Integer type,
                                @Param("difficulty") Integer difficulty,
                                @Param("status") Integer status,
                                @Param("limit") int limit);

    /** 操作日志用：不过滤逻辑删除，返回题干（调用方截断）。 */
    @Select("SELECT LEFT(content, 80) FROM question WHERE id = #{id}")
    String selectContentIncludingDeleted(@Param("id") Long id);

    /* ---------------- 学员端题库 / 刷题（P-B、P-P） ---------------- */

    /** P-B01：全部未删除学科 + 启用阶段数。 */
    @Select("""
            SELECT s.id, s.name, s.description, s.icon, s.theme_color, s.sort_order,
                   (SELECT COUNT(*) FROM stage st
                     WHERE st.subject_id = s.id AND st.status = 1 AND st.delete_flag = 0) AS stage_count
              FROM subject s
             WHERE s.delete_flag = 0
             ORDER BY s.sort_order, s.id
            """)
    List<PortalSubjectRow> selectPortalSubjects();

    /** P-B02：学科下启用阶段 + 已上架题目数。 */
    @Select("""
            SELECT st.id, st.name, st.icon, st.sort_order,
                   (SELECT COUNT(*) FROM question q
                     WHERE q.stage_id = st.id AND q.status = 1 AND q.delete_flag = 0) AS question_count
              FROM stage st
             WHERE st.subject_id = #{subjectId} AND st.status = 1 AND st.delete_flag = 0
             ORDER BY st.sort_order, st.id
            """)
    List<PortalStageRow> selectPortalStages(@Param("subjectId") Long subjectId);

    /** P-B03：已上架题目分页（不含答案/解析），按 id 升序保证「第 N 题」稳定。 */
    @Select("""
            <script>
            SELECT q.id, q.type, q.difficulty, q.content, q.tags,
                   s.id AS subject_id, s.name AS subject_name,
                   st.id AS stage_id, st.name AS stage_name
              FROM question q
              JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0 AND st.status = 1
              JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0
             WHERE q.delete_flag = 0 AND q.status = 1
            <if test="subjectId != null"> AND s.id = #{subjectId}</if>
            <if test="stageId != null"> AND st.id = #{stageId}</if>
            <if test="type != null"> AND q.type = #{type}</if>
            <if test="difficulty != null"> AND q.difficulty = #{difficulty}</if>
            <if test="keyword != null and keyword != ''">
               AND (q.content LIKE CONCAT('%', #{keyword}, '%')
                    OR q.tags LIKE CONCAT('%', #{keyword}, '%'))
            </if>
             ORDER BY q.id ASC
            </script>
            """)
    IPage<PortalQuestionRow> selectPortalQuestionPage(Page<?> page,
                                                     @Param("subjectId") Long subjectId,
                                                     @Param("stageId") Long stageId,
                                                     @Param("type") Integer type,
                                                     @Param("difficulty") Integer difficulty,
                                                     @Param("keyword") String keyword);

    /** P-P01：按条件抽题（顺序 / 随机），只取已上架且阶段启用的题目。 */
    @Select("""
            <script>
            SELECT q.id, q.type, q.difficulty, q.content, q.tags,
                   s.id AS subject_id, s.name AS subject_name,
                   st.id AS stage_id, st.name AS stage_name
              FROM question q
              JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0 AND st.status = 1
              JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0
             WHERE q.delete_flag = 0 AND q.status = 1
            <if test="subjectId != null"> AND s.id = #{subjectId}</if>
            <if test="stageId != null"> AND st.id = #{stageId}</if>
            <if test="type != null"> AND q.type = #{type}</if>
            <if test="difficulty != null"> AND q.difficulty = #{difficulty}</if>
            <choose>
                <when test="random"> ORDER BY RAND() </when>
                <otherwise> ORDER BY q.id ASC </otherwise>
            </choose>
             LIMIT #{limit}
            </script>
            """)
    List<PortalQuestionRow> selectPortalPracticePool(@Param("subjectId") Long subjectId,
                                                     @Param("stageId") Long stageId,
                                                     @Param("type") Integer type,
                                                     @Param("difficulty") Integer difficulty,
                                                     @Param("random") boolean random,
                                                     @Param("limit") int limit);

    /** P-P01：按 id 取已上架题卡（错题重做 / 单题练习）。 */
    @Select("""
            <script>
            SELECT q.id, q.type, q.difficulty, q.content, q.tags,
                   s.id AS subject_id, s.name AS subject_name,
                   st.id AS stage_id, st.name AS stage_name
              FROM question q
              JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0 AND st.status = 1
              JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0
             WHERE q.delete_flag = 0 AND q.status = 1
               AND q.id IN
               <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<PortalQuestionRow> selectPortalQuestionsByIds(@Param("ids") List<Long> ids);

    /** P-B04：单题详情（只允许已上架题目）。 */
    @Select("""
            SELECT q.id, q.type, q.difficulty, q.content, q.answer, q.analysis, q.tags,
                   s.id AS subject_id, s.name AS subject_name,
                   st.id AS stage_id, st.name AS stage_name
              FROM question q
              JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0 AND st.status = 1
              JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0
             WHERE q.id = #{id} AND q.delete_flag = 0 AND q.status = 1
            """)
    PortalQuestionRow selectPortalQuestionById(@Param("id") Long id);

    /** P-P02：判分所需题目快照（含答案与解析）。 */
    @Select("""
            <script>
            SELECT q.id, q.type, q.difficulty, q.content, q.answer, q.analysis, q.tags
              FROM question q
              JOIN stage st ON st.id = q.stage_id AND st.delete_flag = 0 AND st.status = 1
              JOIN subject s ON s.id = st.subject_id AND s.delete_flag = 0
             WHERE q.delete_flag = 0 AND q.status = 1
               AND q.id IN
               <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<PortalGradingQuestionRow> selectPortalGradingQuestions(@Param("ids") List<Long> ids);

    /** P-B03：按页内题目批量聚合答题统计（避免 N+1）。 */
    @Select("""
            <script>
            SELECT question_id, COUNT(*) AS done_count,
                   COALESCE(SUM(is_correct = 1), 0) AS correct_count
              FROM practice_record
             WHERE delete_flag = 0
               AND question_id IN
               <foreach collection="questionIds" item="id" open="(" separator="," close=")">#{id}</foreach>
             GROUP BY question_id
            </script>
            """)
    List<PortalQuestionStatRow> selectPortalPracticeStats(@Param("questionIds") List<Long> questionIds);

    /** P-B04：是否已进入本人错题本。 */
    @Select("""
            SELECT COUNT(*) FROM wrong_question
             WHERE student_id = #{studentId} AND question_id = #{questionId} AND delete_flag = 0
            """)
    long countPortalWrongQuestion(@Param("studentId") Long studentId,
                                  @Param("questionId") Long questionId);

    /** P-W02：错题本题目视图；保留历史资产，不按 question.status / delete_flag 过滤（03 A7）。 */
    @Select("""
            <script>
            SELECT q.id, q.type, q.difficulty, q.content, q.answer, q.analysis,
                   st.id AS stage_id, st.name AS stage_name,
                   s.id AS subject_id, s.name AS subject_name
              FROM question q
              LEFT JOIN stage st ON st.id = q.stage_id
              LEFT JOIN subject s ON s.id = st.subject_id
             WHERE q.id IN
               <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<PortalWrongBookQuestionRow> selectPortalWrongBookQuestions(@Param("ids") List<Long> ids);
}

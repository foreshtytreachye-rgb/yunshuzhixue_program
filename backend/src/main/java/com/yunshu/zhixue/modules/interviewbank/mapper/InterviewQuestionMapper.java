package com.yunshu.zhixue.modules.interviewbank.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.modules.interviewbank.dto.InterviewQuestionRow;
import com.yunshu.zhixue.modules.interviewbank.entity.InterviewQuestion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface InterviewQuestionMapper extends BaseMapper<InterviewQuestion> {

    /** A-I01 列表：主题文本模糊匹配；topic 与 unclassified 由服务层保证互斥。 */
    @Select("""
            <script>
            SELECT q.id, q.content, q.topic, q.tags, q.difficulty,
                   q.source_type, q.source_doc_name, q.source_seq, q.status, q.created_at,
                   s.id AS subject_id, s.name AS subject_name
              FROM interview_question q
              JOIN subject s ON s.id = q.subject_id AND s.delete_flag = 0
             WHERE q.delete_flag = 0
            <if test="keyword != null and keyword != ''">
               AND (q.content LIKE CONCAT('%', #{keyword}, '%')
                    OR q.tags LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="subjectId != null"> AND q.subject_id = #{subjectId}</if>
            <if test="topic != null and topic != ''">
               AND q.topic LIKE CONCAT('%', #{topic}, '%')
            </if>
            <if test="unclassified != null and unclassified">
               AND (q.topic IS NULL OR q.topic = '')
            </if>
            <if test="difficulty != null"> AND q.difficulty = #{difficulty}</if>
             ORDER BY q.created_at DESC, q.id DESC
            </script>
            """)
    IPage<InterviewQuestionRow> selectPageWithSubject(Page<?> page,
                                                      @Param("keyword") String keyword,
                                                      @Param("subjectId") Long subjectId,
                                                      @Param("topic") String topic,
                                                      @Param("unclassified") Boolean unclassified,
                                                      @Param("difficulty") Integer difficulty);

    /** 操作日志用：不过滤逻辑删除，返回题干（调用方截断）。 */
    @Select("SELECT LEFT(content, 80) FROM interview_question WHERE id = #{id}")
    String selectContentIncludingDeleted(@Param("id") Long id);

    /** P-I02 出题：按学科 + 难度随机抽取已上架面试题。 */
    @Select("""
            SELECT * FROM interview_question
             WHERE subject_id = #{subjectId} AND difficulty = #{difficulty}
               AND status = 1 AND delete_flag = 0
             ORDER BY RAND()
             LIMIT #{limit}
            """)
    List<InterviewQuestion> selectRandomPublished(@Param("subjectId") Long subjectId,
                                                  @Param("difficulty") Integer difficulty,
                                                  @Param("limit") int limit);
}

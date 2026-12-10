package com.yunshu.zhixue.modules.subject.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.subject.dto.StageQuestionRow;
import com.yunshu.zhixue.modules.subject.entity.Stage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface StageMapper extends BaseMapper<Stage> {

    /** 全部未删除阶段的题目数，一次查询聚合。 */
    @Select("""
            SELECT st.id AS stage_id, COUNT(q.id) AS question_count
              FROM stage st
              LEFT JOIN question q ON q.stage_id = st.id AND q.delete_flag = 0
             WHERE st.delete_flag = 0
             GROUP BY st.id
            """)
    List<StageQuestionRow> selectQuestionCounts();

    @Select("SELECT COUNT(*) FROM question WHERE stage_id = #{stageId} AND delete_flag = 0")
    long countQuestionsByStage(@Param("stageId") Long stageId);

    /** 操作日志用：不过滤逻辑删除，删除后仍能取到名称。 */
    @Select("SELECT name FROM stage WHERE id = #{id} AND subject_id = #{subjectId}")
    String selectNameIncludingDeleted(@Param("subjectId") Long subjectId, @Param("id") Long id);
}

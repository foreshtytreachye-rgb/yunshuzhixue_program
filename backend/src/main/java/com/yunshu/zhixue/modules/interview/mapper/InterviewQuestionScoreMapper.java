package com.yunshu.zhixue.modules.interview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.interview.entity.InterviewQuestionScore;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface InterviewQuestionScoreMapper extends BaseMapper<InterviewQuestionScore> {

    @Select("""
            SELECT * FROM interview_question_score
             WHERE interview_record_id = #{recordId} AND delete_flag = 0
             ORDER BY question_order, id
            """)
    List<InterviewQuestionScore> selectByRecordId(@Param("recordId") Long recordId);
}

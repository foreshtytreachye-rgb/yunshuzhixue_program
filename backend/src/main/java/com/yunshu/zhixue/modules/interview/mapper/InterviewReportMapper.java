package com.yunshu.zhixue.modules.interview.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.interview.entity.InterviewReport;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InterviewReportMapper extends BaseMapper<InterviewReport> {

    @Select("""
            SELECT * FROM interview_report
             WHERE interview_record_id = #{recordId} AND delete_flag = 0
             LIMIT 1
            """)
    InterviewReport selectByRecordId(@Param("recordId") Long recordId);
}

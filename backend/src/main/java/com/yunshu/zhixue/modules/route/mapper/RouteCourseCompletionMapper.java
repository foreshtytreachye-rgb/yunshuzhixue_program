package com.yunshu.zhixue.modules.route.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.route.dto.RouteCompletionRow;
import com.yunshu.zhixue.modules.route.entity.RouteCourseCompletion;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface RouteCourseCompletionMapper extends BaseMapper<RouteCourseCompletion> {

    /** 学员全部路线课程完成记录（P-R01 / P-R02 / P-R03 进度判定）。 */
    @Select("""
            SELECT route_course_id, completed_at
              FROM route_course_completion
             WHERE student_id = #{studentId}
               AND delete_flag = 0
            """)
    List<RouteCompletionRow> selectByStudent(@Param("studentId") Long studentId);
}

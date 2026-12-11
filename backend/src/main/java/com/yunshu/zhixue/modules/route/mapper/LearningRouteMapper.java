package com.yunshu.zhixue.modules.route.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.route.entity.LearningRoute;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface LearningRouteMapper extends BaseMapper<LearningRoute> {

    /** 操作日志用：不过滤逻辑删除。 */
    @Select("SELECT name FROM learning_route WHERE id = #{id}")
    String selectNameIncludingDeleted(@Param("id") Long id);
}

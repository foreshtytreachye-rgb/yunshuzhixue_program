package com.yunshu.zhixue.modules.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.course.dto.CourseMatchRow;
import com.yunshu.zhixue.modules.course.entity.Course;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface CourseMapper extends BaseMapper<Course> {

    @Select("SELECT COUNT(*) FROM course WHERE delete_flag = 0")
    long countCourses();

    @Select("SELECT COALESCE(SUM(duration_minutes), 0) FROM course WHERE delete_flag = 0")
    long sumDurationMinutes();

    /** 关联学科数：「其他学科」= 主学科为空，不计入。 */
    @Select("""
            SELECT COUNT(*) FROM (
                SELECT subject_id FROM course WHERE delete_flag = 0 AND subject_id IS NOT NULL
                UNION
                SELECT cs.subject_id
                  FROM course_subject cs
                  JOIN course c ON c.id = cs.course_id AND c.delete_flag = 0
                 WHERE cs.delete_flag = 0
            ) t
            """)
    long countRelatedSubjects();

    /** 导入匹配：一次取出全部课程（含已删除），避免逐行查询。 */
    @Select("""
            SELECT id, name, bvid, source, subject_id, delete_flag
              FROM course
            """)
    List<CourseMatchRow> selectAllForImport();

    /** BV 号唯一键删除后仍占用，故不过滤 delete_flag。 */
    @Select("SELECT id FROM course WHERE bvid = #{bvid} LIMIT 1")
    Long selectIdByBvidIncludingDeleted(@Param("bvid") String bvid);

    @Select("SELECT name FROM course WHERE id = #{id}")
    String selectNameIncludingDeleted(@Param("id") Long id);

    @Select("SELECT COALESCE(MAX(sort_order), 0) FROM course WHERE delete_flag = 0")
    int selectMaxSortOrder();

    /** 课程被学习路线引用（删除拦截）。 */
    @Select("SELECT COUNT(*) FROM route_course WHERE course_id = #{courseId} AND delete_flag = 0")
    long countRouteReferences(@Param("courseId") Long courseId);

    @Select("""
            <script>
            SELECT COUNT(DISTINCT rc.course_id)
              FROM route_course rc
              JOIN learning_route r ON r.id = rc.route_id AND r.delete_flag = 0
             WHERE rc.delete_flag = 0
               AND rc.course_id IN
               <foreach collection="courseIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    long countReferencedCourses(@Param("courseIds") List<Long> courseIds);

    @Select("""
            <script>
            SELECT COUNT(DISTINCT rc.route_id)
              FROM route_course rc
              JOIN learning_route r ON r.id = rc.route_id AND r.delete_flag = 0
             WHERE rc.delete_flag = 0
               AND rc.course_id IN
               <foreach collection="courseIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    long countReferencedRoutes(@Param("courseIds") List<Long> courseIds);
}

package com.yunshu.zhixue.modules.route.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.route.dto.CourseCandidateRow;
import com.yunshu.zhixue.modules.route.dto.PortalRouteCourseRow;
import com.yunshu.zhixue.modules.route.dto.RouteCourseRow;
import com.yunshu.zhixue.modules.route.dto.RouteSubjectLinkRow;
import com.yunshu.zhixue.modules.route.entity.RouteCourse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface RouteCourseMapper extends BaseMapper<RouteCourse> {

    /** 关联替换需看到已逻辑删除的行（uk_route_course 不含 delete_flag）。 */
    @Select("""
            SELECT id, route_id, course_id, sort_order, created_at, updated_at, delete_flag
              FROM route_course
             WHERE route_id = #{routeId}
            """)
    List<RouteCourse> selectAllByRouteIncludingDeleted(@Param("routeId") Long routeId);

    /** A-R01：一次取出全部路线的生效课程（JOIN 未删除课程）。 */
    @Select("""
            SELECT rc.route_id, c.id AS course_id, c.name, c.bvid, c.duration_minutes, rc.sort_order
              FROM route_course rc
              JOIN course c ON c.id = rc.course_id AND c.delete_flag = 0
             WHERE rc.delete_flag = 0
             ORDER BY rc.route_id, rc.sort_order, rc.course_id
            """)
    List<RouteCourseRow> selectActiveByAllRoutes();

    @Select("""
            SELECT rc.route_id, c.id AS course_id, c.name, c.bvid, c.duration_minutes, rc.sort_order
              FROM route_course rc
              JOIN course c ON c.id = rc.course_id AND c.delete_flag = 0
             WHERE rc.delete_flag = 0
               AND rc.route_id = #{routeId}
             ORDER BY rc.sort_order, rc.course_id
            """)
    List<RouteCourseRow> selectActiveByRoute(@Param("routeId") Long routeId);

    @Select("SELECT COALESCE(MAX(sort_order), 0) FROM route_course WHERE route_id = #{routeId} AND delete_flag = 0")
    int selectMaxSortOrder(@Param("routeId") Long routeId);

    /** 重新添加已移除的课程：行翻转 delete_flag 并追加到末尾。 */
    @Update("""
            UPDATE route_course
               SET delete_flag = 0, sort_order = #{sortOrder}, updated_at = #{updatedAt}
             WHERE id = #{id}
            """)
    int restore(@Param("id") Long id,
                @Param("sortOrder") Integer sortOrder,
                @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE route_course SET delete_flag = 1, updated_at = #{updatedAt} WHERE id = #{id}")
    int markDeleted(@Param("id") Long id, @Param("updatedAt") LocalDateTime updatedAt);

    @Update("""
            UPDATE route_course
               SET sort_order = #{sortOrder}, updated_at = #{updatedAt}
             WHERE id = #{id} AND delete_flag = 0
            """)
    int updateSortOrder(@Param("id") Long id,
                        @Param("sortOrder") Integer sortOrder,
                        @Param("updatedAt") LocalDateTime updatedAt);

    /** 候选课程：课程库全量（可按名称模糊），排序与课程库列表一致。 */
    @Select("""
            <script>
            SELECT c.id AS course_id, c.name, c.bvid, c.duration_minutes, c.subject_id, c.sort_order
              FROM course c
             WHERE c.delete_flag = 0
            <if test="keyword != null and keyword != ''">
               AND c.name LIKE CONCAT('%', #{keyword}, '%')
            </if>
             ORDER BY (c.sort_order IS NULL), c.sort_order, c.id DESC
            </script>
            """)
    List<CourseCandidateRow> selectActiveCourses(@Param("keyword") String keyword);

    @Select("SELECT course_id, subject_id FROM course_subject WHERE delete_flag = 0")
    List<RouteSubjectLinkRow> selectActiveCourseSubjectLinks();

    /** P-R01：一次取出全部生效路线的课程（含路线课程 id、来源与封面）。 */
    @Select("""
            SELECT rc.id AS route_course_id, rc.route_id, c.id AS course_id, c.name,
                   c.bvid, c.duration_minutes, c.source, c.cover_url, rc.sort_order
              FROM route_course rc
              JOIN course c ON c.id = rc.course_id AND c.delete_flag = 0
             WHERE rc.delete_flag = 0
             ORDER BY rc.route_id, rc.sort_order, rc.course_id
            """)
    List<PortalRouteCourseRow> selectPortalActiveCourses();

    /** P-R02：单条路线的生效课程，按学习顺序返回。 */
    @Select("""
            SELECT rc.id AS route_course_id, rc.route_id, c.id AS course_id, c.name,
                   c.bvid, c.duration_minutes, c.source, c.cover_url, rc.sort_order
              FROM route_course rc
              JOIN course c ON c.id = rc.course_id AND c.delete_flag = 0
             WHERE rc.delete_flag = 0
               AND rc.route_id = #{routeId}
             ORDER BY rc.sort_order, rc.course_id
            """)
    List<PortalRouteCourseRow> selectPortalActiveByRoute(@Param("routeId") Long routeId);

    @Select("""
            <script>
            SELECT id FROM course
             WHERE delete_flag = 0
               AND id IN
               <foreach collection="courseIds" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<Long> selectActiveCourseIds(@Param("courseIds") List<Long> courseIds);
}

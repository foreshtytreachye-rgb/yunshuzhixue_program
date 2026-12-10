package com.yunshu.zhixue.modules.course.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.yunshu.zhixue.modules.course.dto.CourseSubjectNameRow;
import com.yunshu.zhixue.modules.course.entity.CourseSubject;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface CourseSubjectMapper extends BaseMapper<CourseSubject> {

    /** 列表页：一次取出本页课程的额外学科及学科名。 */
    @Select("""
            <script>
            SELECT cs.course_id, cs.subject_id, s.name AS subject_name
              FROM course_subject cs
              JOIN subject s ON s.id = cs.subject_id AND s.delete_flag = 0
             WHERE cs.delete_flag = 0
               AND cs.course_id IN
               <foreach collection="courseIds" item="id" open="(" separator="," close=")">#{id}</foreach>
             ORDER BY cs.course_id, cs.id
            </script>
            """)
    List<CourseSubjectNameRow> selectNamesByCourseIds(@Param("courseIds") List<Long> courseIds);

    /** 关联替换需看到已逻辑删除的行（uk_course_subject 不含 delete_flag）。 */
    @Select("""
            SELECT id, course_id, subject_id, created_at, updated_at, delete_flag
              FROM course_subject
             WHERE course_id = #{courseId}
            """)
    List<CourseSubject> selectAllByCourseIncludingDeleted(@Param("courseId") Long courseId);

    /** 恢复被逻辑删除的关联行（uk_course_subject 不含 delete_flag，只能行翻转）。 */
    @Update("UPDATE course_subject SET delete_flag = 0, updated_at = #{updatedAt} WHERE id = #{id}")
    int restore(@Param("id") Long id, @Param("updatedAt") LocalDateTime updatedAt);

    @Update("UPDATE course_subject SET delete_flag = 1, updated_at = #{updatedAt} WHERE id = #{id}")
    int markDeleted(@Param("id") Long id, @Param("updatedAt") LocalDateTime updatedAt);
}

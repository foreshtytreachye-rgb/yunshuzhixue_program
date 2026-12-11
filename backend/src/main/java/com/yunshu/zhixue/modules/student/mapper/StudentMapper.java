package com.yunshu.zhixue.modules.student.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yunshu.zhixue.modules.student.dto.StudentInterviewCountRow;
import com.yunshu.zhixue.modules.student.dto.StudentInterviewRow;
import com.yunshu.zhixue.modules.student.dto.StudentPracticeStatRow;
import com.yunshu.zhixue.modules.student.dto.StudentRow;
import com.yunshu.zhixue.modules.student.entity.Student;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface StudentMapper extends BaseMapper<Student> {

    /** 注册查重：唯一键含已删除占位，故不限制 delete_flag。 */
    @Select("SELECT COUNT(*) FROM student WHERE mobile = #{mobile}")
    long countByMobileAny(@Param("mobile") String mobile);

    @Select("SELECT * FROM student WHERE delete_flag = 0 AND mobile = #{mobile} LIMIT 1")
    Student selectByMobile(@Param("mobile") String mobile);

    /** 密码登录：手机号或邮箱命中，最多取 2 条用于识别异常重复。 */
    @Select("""
            SELECT * FROM student
             WHERE delete_flag = 0
               AND (mobile = #{account} OR email = #{account})
             LIMIT 2
            """)
    List<Student> selectByAccount(@Param("account") String account);

    /** 资料保存前的邮箱查重：唯一键含已删除占位，排除当前学员。 */
    @Select("SELECT COUNT(*) FROM student WHERE email = #{email} AND id <> #{id}")
    long countByEmailAnyExcludingId(@Param("email") String email, @Param("id") Long id);

    /** 个人中心「待复习错题」数（D4-23 增补：与原型文案一致）。 */
    @Select("SELECT COUNT(*) FROM wrong_question WHERE student_id = #{studentId} AND status = 1 AND delete_flag = 0")
    long countPendingWrongQuestions(@Param("studentId") Long studentId);

    /** A-U01 列表：昵称或手机号模糊匹配，固定按注册时间倒序。 */
    @Select("""
            <script>
            SELECT id, mobile, nickname, avatar, email, status, last_login_at, created_at
              FROM student
             WHERE delete_flag = 0
            <if test="keyword != null and keyword != ''">
               AND (nickname LIKE CONCAT('%', #{keyword}, '%')
                    OR mobile LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="status != null"> AND status = #{status}</if>
             ORDER BY created_at DESC, id DESC
            </script>
            """)
    IPage<StudentRow> selectStudentPage(Page<?> page,
                                        @Param("keyword") String keyword,
                                        @Param("status") Integer status);

    /** A-U08 导出：与列表同筛选，不分页。 */
    @Select("""
            <script>
            SELECT id, mobile, nickname, avatar, email, status, last_login_at, created_at
              FROM student
             WHERE delete_flag = 0
            <if test="keyword != null and keyword != ''">
               AND (nickname LIKE CONCAT('%', #{keyword}, '%')
                    OR mobile LIKE CONCAT('%', #{keyword}, '%'))
            </if>
            <if test="status != null"> AND status = #{status}</if>
             ORDER BY created_at DESC, id DESC
            </script>
            """)
    List<StudentRow> selectForExport(@Param("keyword") String keyword,
                                     @Param("status") Integer status);

    /** 按页内学员批量聚合刷题统计，避免 N+1。 */
    @Select("""
            <script>
            SELECT student_id,
                   COUNT(DISTINCT DATE(DATE_ADD(practiced_at, INTERVAL 8 HOUR))) AS study_days,
                   COUNT(*) AS practice_count,
                   COALESCE(SUM(is_correct), 0) AS correct_count
              FROM practice_record
             WHERE delete_flag = 0
               AND student_id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
             GROUP BY student_id
            </script>
            """)
    List<StudentPracticeStatRow> selectPracticeStats(@Param("ids") List<Long> ids);

    /** 按页内学员批量聚合面试次数。 */
    @Select("""
            <script>
            SELECT student_id, COUNT(*) AS interview_count
              FROM interview_record
             WHERE delete_flag = 0
               AND student_id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
             GROUP BY student_id
            </script>
            """)
    List<StudentInterviewCountRow> selectInterviewCounts(@Param("ids") List<Long> ids);

    @Select("""
            SELECT COUNT(*)
              FROM route_course_completion
             WHERE student_id = #{studentId} AND delete_flag = 0
            """)
    long countCourseCompletions(@Param("studentId") Long studentId);

    /** A-U07 学员面试记录（弹窗内分页）。 */
    @Select("""
            SELECT ir.id, ir.completed_at, ir.difficulty, ir.question_count, ir.overall_score,
                   s.name AS subject_name
              FROM interview_record ir
              LEFT JOIN subject s ON s.id = ir.subject_id
             WHERE ir.student_id = #{studentId} AND ir.delete_flag = 0
             ORDER BY ir.completed_at DESC, ir.id DESC
            """)
    IPage<StudentInterviewRow> selectInterviewPage(Page<?> page,
                                                   @Param("studentId") Long studentId);
}

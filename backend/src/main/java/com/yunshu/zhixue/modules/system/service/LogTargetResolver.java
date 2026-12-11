package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.course.mapper.CourseMapper;
import com.yunshu.zhixue.modules.interviewbank.mapper.InterviewQuestionMapper;
import com.yunshu.zhixue.modules.question.mapper.QuestionMapper;
import com.yunshu.zhixue.modules.route.mapper.LearningRouteMapper;
import com.yunshu.zhixue.modules.subject.mapper.StageMapper;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import com.yunshu.zhixue.modules.system.entity.AdminUser;
import com.yunshu.zhixue.modules.system.entity.Role;
import com.yunshu.zhixue.modules.system.mapper.AdminUserMapper;
import com.yunshu.zhixue.modules.system.mapper.RoleMapper;
import org.springframework.stereotype.Component;

/** 操作日志 SpEL 辅助：把 id 解析为可读名称。 */
@Component("logTarget")
public class LogTargetResolver {

    private final AdminUserMapper adminUserMapper;
    private final RoleMapper roleMapper;
    private final SubjectMapper subjectMapper;
    private final StageMapper stageMapper;
    private final CourseMapper courseMapper;
    private final LearningRouteMapper learningRouteMapper;
    private final QuestionMapper questionMapper;
    private final InterviewQuestionMapper interviewQuestionMapper;

    public LogTargetResolver(AdminUserMapper adminUserMapper,
                             RoleMapper roleMapper,
                             SubjectMapper subjectMapper,
                             StageMapper stageMapper,
                             CourseMapper courseMapper,
                             LearningRouteMapper learningRouteMapper,
                             QuestionMapper questionMapper,
                             InterviewQuestionMapper interviewQuestionMapper) {
        this.adminUserMapper = adminUserMapper;
        this.roleMapper = roleMapper;
        this.subjectMapper = subjectMapper;
        this.stageMapper = stageMapper;
        this.courseMapper = courseMapper;
        this.learningRouteMapper = learningRouteMapper;
        this.questionMapper = questionMapper;
        this.interviewQuestionMapper = interviewQuestionMapper;
    }

    public String userName(Long id) {
        AdminUser user = id == null ? null : adminUserMapper.selectById(id);
        return user == null ? "用户#" + id : user.getUsername();
    }

    public String roleName(Long id) {
        Role role = id == null ? null : roleMapper.selectById(id);
        return role == null ? "角色#" + id : role.getName();
    }

    public String subjectName(Long id) {
        String name = id == null ? null : subjectMapper.selectNameIncludingDeleted(id);
        return name == null ? "学科#" + id : name;
    }

    public String stageName(Long subjectId, Long id) {
        String name = subjectId == null || id == null
                ? null
                : stageMapper.selectNameIncludingDeleted(subjectId, id);
        return name == null ? "阶段#" + id : name;
    }

    public String courseName(Long id) {
        String name = id == null ? null : courseMapper.selectNameIncludingDeleted(id);
        return name == null ? "课程#" + id : name;
    }

    public String routeName(Long id) {
        String name = id == null ? null : learningRouteMapper.selectNameIncludingDeleted(id);
        return name == null ? "学习路线#" + id : name;
    }

    public String questionName(Long id) {
        String content = id == null ? null : questionMapper.selectContentIncludingDeleted(id);
        return content == null ? "题目#" + id : truncate(content);
    }

    public String questionText(String content) {
        if (content == null || content.isBlank()) {
            return "题目";
        }
        return truncate(content.trim());
    }

    public String interviewQuestionName(Long id) {
        String content = id == null ? null : interviewQuestionMapper.selectContentIncludingDeleted(id);
        return content == null ? "面试题#" + id : truncate(content);
    }

    public String interviewQuestionText(String content) {
        if (content == null || content.isBlank()) {
            return "面试题";
        }
        return truncate(content.trim());
    }

    private String truncate(String value) {
        String singleLine = value.replaceAll("\\s+", " ").trim();
        return singleLine.length() > 80 ? singleLine.substring(0, 80) + "…" : singleLine;
    }
}

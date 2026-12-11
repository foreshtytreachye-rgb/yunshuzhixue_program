package com.yunshu.zhixue.modules.student.service;

import com.yunshu.zhixue.modules.student.entity.Student;
import com.yunshu.zhixue.modules.student.mapper.StudentMapper;
import com.yunshu.zhixue.security.JwtAudience;
import com.yunshu.zhixue.security.LoginUser;
import com.yunshu.zhixue.security.PortalIdentityProvider;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/** 学员端身份装载实现：账号禁用/删除时返回空，过滤器据此返回 401。 */
@Component
public class StudentIdentityProviderImpl implements PortalIdentityProvider {

    private final StudentMapper studentMapper;

    public StudentIdentityProviderImpl(StudentMapper studentMapper) {
        this.studentMapper = studentMapper;
    }

    @Override
    public Optional<LoginUser> load(Long studentId) {
        Student student = studentMapper.selectById(studentId);
        if (student == null || student.getStatus() == null || student.getStatus() != 1) {
            return Optional.empty();
        }
        return Optional.of(new LoginUser(
                student.getId(),
                student.getMobile(),
                JwtAudience.PORTAL,
                null,
                null,
                null,
                Set.of()));
    }
}

package com.yunshu.zhixue.modules.student.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.yunshu.zhixue.common.exception.BusinessException;
import com.yunshu.zhixue.common.exception.ErrorCode;
import com.yunshu.zhixue.common.util.MaskingUtil;
import com.yunshu.zhixue.modules.student.dto.PortalProfileResponse;
import com.yunshu.zhixue.modules.student.dto.PortalProfileUpdateRequest;
import com.yunshu.zhixue.modules.student.dto.StudentInterviewCountRow;
import com.yunshu.zhixue.modules.student.dto.StudentPracticeStatRow;
import com.yunshu.zhixue.modules.student.entity.Student;
import com.yunshu.zhixue.modules.student.mapper.StudentMapper;
import com.yunshu.zhixue.modules.subject.entity.Subject;
import com.yunshu.zhixue.modules.subject.mapper.SubjectMapper;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.regex.Pattern;

/** 学员端个人中心（P-M01、P-M02）。 */
@Service
public class PortalProfileService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");
    private static final int MAX_NICKNAME_LENGTH = 20;
    private static final int MAX_EMAIL_LENGTH = 100;
    private static final int MAX_AVATAR_LENGTH = 500;

    private final StudentMapper studentMapper;
    private final SubjectMapper subjectMapper;

    public PortalProfileService(StudentMapper studentMapper, SubjectMapper subjectMapper) {
        this.studentMapper = studentMapper;
        this.subjectMapper = subjectMapper;
    }

    public PortalProfileResponse get(Long studentId) {
        Student student = requireStudent(studentId);
        StudentPracticeStatRow stat = studentMapper.selectPracticeStats(List.of(studentId))
                .stream().findFirst().orElse(null);
        long interviewCount = studentMapper.selectInterviewCounts(List.of(studentId))
                .stream().findFirst().map(StudentInterviewCountRow::getInterviewCount).orElse(0L);
        long wrongQuestionCount = studentMapper.countPendingWrongQuestions(studentId);

        long practiceCount = stat == null || stat.getPracticeCount() == null ? 0 : stat.getPracticeCount();
        long totalDays = stat == null || stat.getStudyDays() == null ? 0 : stat.getStudyDays();
        long correctCount = stat == null || stat.getCorrectCount() == null ? 0 : stat.getCorrectCount();
        int accuracyRate = practiceCount == 0 ? 0 : (int) Math.round(correctCount * 100.0 / practiceCount);

        return new PortalProfileResponse(
                student.getId(),
                student.getNickname(),
                MaskingUtil.maskMobile(student.getMobile()),
                student.getEmail(),
                student.getGender(),
                student.getPreferredSubjectId(),
                student.getAvatar(),
                student.getGuideFinished() != null && student.getGuideFinished() == 1,
                new PortalProfileResponse.Stats(practiceCount, interviewCount, wrongQuestionCount),
                new PortalProfileResponse.Study(totalDays, accuracyRate));
    }

    @Transactional
    public void update(Long studentId, PortalProfileUpdateRequest request) {
        requireStudent(studentId);
        LambdaUpdateWrapper<Student> update = Wrappers.lambdaUpdate();
        boolean changed = false;

        if (request.nickname() != null) {
            String nickname = request.nickname().trim();
            if (nickname.isEmpty() || nickname.length() > MAX_NICKNAME_LENGTH) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "用户名需为 1-20 个字符");
            }
            update.set(Student::getNickname, nickname);
            changed = true;
        }

        if (request.email() != null) {
            String email = blankToNull(request.email());
            if (email != null) {
                if (email.length() > MAX_EMAIL_LENGTH || !EMAIL_PATTERN.matcher(email).matches()) {
                    throw new BusinessException(ErrorCode.PARAM_INVALID, "请输入正确的邮箱地址");
                }
                if (studentMapper.countByEmailAnyExcludingId(email, studentId) > 0) {
                    throw new BusinessException(ErrorCode.STUDENT_CONTACT_TAKEN, "该邮箱已被使用");
                }
            }
            update.set(Student::getEmail, email);
            changed = true;
        }

        if (request.gender() != null) {
            if (request.gender() < 0 || request.gender() > 2) {
                throw new BusinessException(ErrorCode.PARAM_INVALID, "性别只能为 0 保密 / 1 男 / 2 女");
            }
            update.set(Student::getGender, request.gender());
            changed = true;
        }

        if (request.preferredSubjectId() != null) {
            Long subjectId = request.preferredSubjectId() == 0 ? null : request.preferredSubjectId();
            if (subjectId != null) {
                Subject subject = subjectMapper.selectById(subjectId);
                if (subject == null) {
                    throw new BusinessException(ErrorCode.NOT_FOUND, "学科不存在");
                }
            }
            update.set(Student::getPreferredSubjectId, subjectId);
            changed = true;
        }

        if (request.avatar() != null) {
            String avatar = blankToNull(request.avatar());
            if (avatar != null) {
                if (avatar.length() > MAX_AVATAR_LENGTH || !avatar.startsWith("/files/")) {
                    throw new BusinessException(ErrorCode.PARAM_INVALID, "头像必须为站内 /files 链接");
                }
            }
            update.set(Student::getAvatar, avatar);
            changed = true;
        }

        if (!changed) {
            return;
        }
        update.eq(Student::getId, studentId)
                .set(Student::getUpdatedAt, LocalDateTime.now(ZoneOffset.UTC));
        try {
            studentMapper.update(null, update);
        } catch (DuplicateKeyException ex) {
            throw new BusinessException(ErrorCode.STUDENT_CONTACT_TAKEN, "该邮箱已被使用");
        }
    }

    private Student requireStudent(Long studentId) {
        Student student = studentMapper.selectById(studentId);
        if (student == null) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED);
        }
        return student;
    }

    private String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

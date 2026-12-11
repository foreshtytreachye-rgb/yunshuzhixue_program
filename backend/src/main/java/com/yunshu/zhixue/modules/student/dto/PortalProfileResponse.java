package com.yunshu.zhixue.modules.student.dto;

/** P-M01 学员个人资料与学习数据。 */
public record PortalProfileResponse(
        Long id,
        String nickname,
        String mobile,
        String email,
        Integer gender,
        Long preferredSubjectId,
        String avatar,
        boolean guideFinished,
        Stats stats,
        Study study
) {

    public record Stats(long practiceCount, long interviewCount, long wrongQuestionCount) {
    }

    public record Study(long totalDays, int accuracyRate) {
    }
}

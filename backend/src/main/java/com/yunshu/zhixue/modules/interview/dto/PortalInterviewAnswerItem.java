package com.yunshu.zhixue.modules.interview.dto;

/** P-I04 结束面试入参中的单题作答。 */
public record PortalInterviewAnswerItem(
        Integer order,
        String studentAnswer,
        Integer durationSeconds
) {
}

package com.yunshu.zhixue.modules.interview.dto;

/** P-I02 发起面试入参。 */
public record PortalInterviewStartRequest(Long subjectId, Integer difficulty, Integer count) {
}

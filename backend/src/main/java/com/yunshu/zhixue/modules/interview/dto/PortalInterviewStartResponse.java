package com.yunshu.zhixue.modules.interview.dto;

/** P-I02 发起面试响应：开场白 + 主问题总数，不再一次性下发题目。 */
public record PortalInterviewStartResponse(
        String sessionId,
        String opening,
        int questionCount
) {
}

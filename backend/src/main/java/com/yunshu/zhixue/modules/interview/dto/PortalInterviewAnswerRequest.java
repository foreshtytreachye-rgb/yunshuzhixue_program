package com.yunshu.zhixue.modules.interview.dto;

/** P-I03 一轮对话入参：服务端根据当前环节判断回答的是自我介绍/追问/主问题。 */
public record PortalInterviewAnswerRequest(
        String studentAnswer,
        Integer durationSeconds
) {
}

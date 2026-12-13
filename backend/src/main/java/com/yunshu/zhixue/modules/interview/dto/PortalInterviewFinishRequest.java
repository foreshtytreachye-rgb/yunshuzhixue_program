package com.yunshu.zhixue.modules.interview.dto;

import java.util.List;

/** P-I04 结束面试入参。 */
public record PortalInterviewFinishRequest(List<PortalInterviewAnswerItem> answers) {
}

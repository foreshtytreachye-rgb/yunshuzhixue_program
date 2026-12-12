package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/** P-P02 提交作答入参。 */
public record PortalPracticeSubmitRequest(
        List<PortalPracticeAnswerItem> answers,
        Integer mode
) {
}

package com.yunshu.zhixue.modules.route.dto;

import java.util.List;

/** 候选课程响应（A-R11）。 */
public record RouteCandidatesResponse(Long routeId, List<RouteCandidateGroup> groups) {
}

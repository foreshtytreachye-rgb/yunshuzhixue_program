package com.yunshu.zhixue.modules.study.dto;

import java.util.List;

/** P-W03 错题重做入参（ids 为 wrong_question.id）。 */
public record PortalWrongBookRedoRequest(List<Long> ids) {
}

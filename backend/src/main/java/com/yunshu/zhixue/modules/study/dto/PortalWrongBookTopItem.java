package com.yunshu.zhixue.modules.study.dto;

/** P-W01 高频错题 Top3（D4-28 增补 id 供直接重做）。 */
public record PortalWrongBookTopItem(
        Long id,
        Long questionId,
        String content,
        int errorCount
) {
}

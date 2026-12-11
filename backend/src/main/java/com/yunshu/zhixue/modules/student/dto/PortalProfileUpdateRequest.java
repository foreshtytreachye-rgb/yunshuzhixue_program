package com.yunshu.zhixue.modules.student.dto;

/** P-M02 修改学员资料入参；字段缺省表示不修改，空字符串表示清空可空字段。 */
public record PortalProfileUpdateRequest(
        String nickname,
        String email,
        Integer gender,
        Long preferredSubjectId,
        String avatar
) {
}

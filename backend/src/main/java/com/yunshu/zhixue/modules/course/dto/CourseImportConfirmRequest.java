package com.yunshu.zhixue.modules.course.dto;

import jakarta.validation.constraints.NotBlank;

/** 导入确认（A-C07）：只携带预览令牌，数据以服务端预览结果为准。 */
public record CourseImportConfirmRequest(
        @NotBlank(message = "预览令牌不能为空")
        String previewToken
) {
}

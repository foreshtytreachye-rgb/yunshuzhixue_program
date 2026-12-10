package com.yunshu.zhixue.modules.system.dto;

import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record UserBatchDeleteRequest(
        @NotEmpty(message = "请选择用户")
        List<Long> ids
) {
}

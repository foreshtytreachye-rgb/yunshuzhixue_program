package com.yunshu.zhixue.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;

/** A-A01 后台登录入参：account = 用户名或手机号。 */
public record AdminLoginRequest(
        @NotBlank(message = "请输入用户名或手机号")
        String account,
        @NotBlank(message = "请输入密码")
        String password
) {
}

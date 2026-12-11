package com.yunshu.zhixue.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** P-A03 账号密码登录入参：account = 手机号或邮箱。 */
public record PasswordLoginRequest(
        @NotBlank(message = "请输入手机号或邮箱")
        @Size(max = 100, message = "账号长度不能超过 100 个字符")
        String account,
        @NotBlank(message = "请输入密码")
        String password
) {
}

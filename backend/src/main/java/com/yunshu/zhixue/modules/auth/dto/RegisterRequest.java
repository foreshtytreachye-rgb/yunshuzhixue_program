package com.yunshu.zhixue.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** P-A02 学员注册入参（确认密码由前端本地校验）。 */
public record RegisterRequest(
        @NotBlank(message = "请输入手机号")
        @Pattern(regexp = "^1\\d{10}$", message = "请输入正确的 11 位手机号")
        String mobile,
        @NotBlank(message = "请输入验证码")
        @Pattern(regexp = "^\\d{6}$", message = "请输入 6 位验证码")
        String code,
        @NotBlank(message = "请设置密码")
        @Size(min = 6, max = 20, message = "密码长度需为 6-20 位")
        String password
) {
}

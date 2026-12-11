package com.yunshu.zhixue.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** P-A04 手机验证码登录入参。 */
public record SmsLoginRequest(
        @NotBlank(message = "请输入手机号")
        @Pattern(regexp = "^1\\d{10}$", message = "请输入正确的 11 位手机号")
        String mobile,
        @NotBlank(message = "请输入验证码")
        @Pattern(regexp = "^\\d{6}$", message = "请输入 6 位验证码")
        String code
) {
}

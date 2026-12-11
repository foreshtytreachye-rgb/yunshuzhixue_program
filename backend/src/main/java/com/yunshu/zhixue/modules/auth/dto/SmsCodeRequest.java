package com.yunshu.zhixue.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** P-A01 发送短信验证码入参。 */
public record SmsCodeRequest(
        @NotBlank(message = "请输入手机号")
        @Pattern(regexp = "^1\\d{10}$", message = "请输入正确的 11 位手机号")
        String mobile,
        @NotBlank(message = "请选择验证码用途")
        @Pattern(regexp = "register|login|reset", message = "验证码用途不合法")
        String type
) {
}

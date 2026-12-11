package com.yunshu.zhixue.modules.auth.dto;

/** P-A01 发送短信验证码响应；devCode 仅开发态返回。 */
public record SmsCodeResponse(int expireSeconds, String devCode) {
}

package com.yunshu.zhixue.common.exception;

import org.springframework.http.HttpStatus;

/**
 * 业务错误码（04 附录 B）。code 为 5 位业务码，HTTP 状态码与其语义一致。
 */
public enum ErrorCode {

    // ---------- 通用 1xxxx ----------
    PARAM_INVALID(10000, HttpStatus.BAD_REQUEST, "参数校验失败"),
    UNAUTHORIZED(10001, HttpStatus.UNAUTHORIZED, "登录状态已失效，请重新登录"),
    FORBIDDEN(10002, HttpStatus.FORBIDDEN, "无权限执行该操作"),
    NOT_FOUND(10003, HttpStatus.NOT_FOUND, "资源不存在"),
    CONFLICT(10004, HttpStatus.CONFLICT, "资源冲突，请刷新后重试"),
    TOO_MANY_REQUESTS(10005, HttpStatus.TOO_MANY_REQUESTS, "操作过于频繁，请稍后再试"),
    INTERNAL_ERROR(10006, HttpStatus.INTERNAL_SERVER_ERROR, "系统繁忙，请稍后重试"),
    MALFORMED_JSON(10007, HttpStatus.BAD_REQUEST, "请求体格式错误"),
    FILE_INVALID(10008, HttpStatus.BAD_REQUEST, "文件类型或大小不符合要求"),

    // ---------- 学员端 2xxxx ----------
    STUDENT_CONTACT_TAKEN(20001, HttpStatus.CONFLICT, "联系方式已被使用"),
    SMS_CODE_INVALID(20002, HttpStatus.BAD_REQUEST, "验证码错误或已失效"),
    STUDENT_BAD_CREDENTIALS(20003, HttpStatus.BAD_REQUEST, "账号或密码错误"),
    STUDENT_LOCKED(20004, HttpStatus.LOCKED, "连续登录失败次数过多，请 5 分钟后重试"),
    STUDENT_DISABLED(20005, HttpStatus.FORBIDDEN, "账号已被禁用"),
    SMS_DAILY_LIMIT(20006, HttpStatus.TOO_MANY_REQUESTS, "验证码发送次数已达每日上限"),
    INTERVIEW_QUOTA_EXHAUSTED(20007, HttpStatus.TOO_MANY_REQUESTS, "今日 AI 面试次数已用完"),
    INTERVIEW_SESSION_NOT_FOUND(20008, HttpStatus.NOT_FOUND, "面试会话不存在或已过期"),
    QUESTION_POOL_INSUFFICIENT(20009, HttpStatus.CONFLICT, "可出题数量不足"),
    AI_UNAVAILABLE(20010, HttpStatus.SERVICE_UNAVAILABLE, "AI 服务暂不可用，请稍后再试"),
    WRONG_QUESTION_NOT_FOUND(20011, HttpStatus.NOT_FOUND, "错题目标不存在"),

    // ---------- 管理端 3xxxx ----------
    ADMIN_NAME_TAKEN(30001, HttpStatus.CONFLICT, "名称、用户名或编码已存在"),
    ADMIN_MOBILE_TAKEN(30002, HttpStatus.CONFLICT, "手机号已存在"),
    ROLE_IN_USE(30003, HttpStatus.CONFLICT, "角色下存在用户，不可删除"),
    PROTECTED_ACCOUNT(30004, HttpStatus.CONFLICT, "内置账号、超级管理员角色或当前登录账号不可操作"),
    IMPORT_INVALID(30005, HttpStatus.BAD_REQUEST, "导入内容校验失败"),
    INVALID_STATE_TRANSITION(30006, HttpStatus.CONFLICT, "当前状态不允许该操作"),
    REFERENCED_RESOURCE(30007, HttpStatus.CONFLICT, "存在关联内容，不可删除"),
    PERMISSION_SAVE_FAILED(30008, HttpStatus.BAD_REQUEST, "权限保存失败"),
    ADMIN_BAD_CREDENTIALS(30009, HttpStatus.BAD_REQUEST, "账号或密码错误"),
    ADMIN_LOCKED(30010, HttpStatus.LOCKED, "连续登录失败次数过多，请 5 分钟后重试"),
    ADMIN_DISABLED(30011, HttpStatus.FORBIDDEN, "账号已被禁用");

    private final int code;
    private final HttpStatus httpStatus;
    private final String message;

    ErrorCode(int code, HttpStatus httpStatus, String message) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.message = message;
    }

    public int code() {
        return code;
    }

    public HttpStatus httpStatus() {
        return httpStatus;
    }

    public String message() {
        return message;
    }
}

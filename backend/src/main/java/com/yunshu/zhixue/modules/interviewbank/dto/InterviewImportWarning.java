package com.yunshu.zhixue.modules.interviewbank.dto;

/** 导入警告行（A-I07，最多返回 200 条；当前仅「难度留空」）。 */
public record InterviewImportWarning(int row, String reason) {
}

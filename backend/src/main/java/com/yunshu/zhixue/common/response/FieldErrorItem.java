package com.yunshu.zhixue.common.response;

/** 参数校验失败明细（04 §2.3）。 */
public record FieldErrorItem(String field, String reason) {
}

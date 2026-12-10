package com.yunshu.zhixue.common.response;

/** 批量导入行级校验失败明细（业务码 30005，04 §2.3）。 */
public record FileErrorItem(int row, String field, String reason) {
}

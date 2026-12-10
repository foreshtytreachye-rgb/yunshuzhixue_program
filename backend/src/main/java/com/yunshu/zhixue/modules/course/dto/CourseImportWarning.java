package com.yunshu.zhixue.modules.course.dto;

/** 导入预览警告行（A-C06），警告行仍会入库。 */
public record CourseImportWarning(int row, String reason) {
}

package com.yunshu.zhixue.modules.course.dto;

import java.util.List;

/** Redis 中的导入预览载荷：确认阶段据此入库，不信任客户端提交的数据。 */
public record CourseImportPayload(
        String fileName,
        int batchBase,
        List<CourseImportParsedRow> rows
) {
}

package com.yunshu.zhixue.modules.system.dto;

import java.time.LocalDateTime;

/** 操作日志事件：请求线程采集完成后异步落库。 */
public record OperationLogEvent(
        Long userId,
        String username,
        String action,
        String targetType,
        String targetName,
        String ip,
        LocalDateTime createdAt
) {
}

package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.modules.system.dto.OperationLogEvent;
import com.yunshu.zhixue.modules.system.entity.OperationLog;
import com.yunshu.zhixue.modules.system.mapper.OperationLogMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/** 异步落库操作日志；失败不影响主流程。 */
@Component
public class OperationLogListener {

    private static final Logger log = LoggerFactory.getLogger(OperationLogListener.class);

    private final OperationLogMapper operationLogMapper;

    public OperationLogListener(OperationLogMapper operationLogMapper) {
        this.operationLogMapper = operationLogMapper;
    }

    @Async
    @EventListener
    public void onOperationLog(OperationLogEvent event) {
        try {
            OperationLog entity = new OperationLog();
            entity.setUserId(event.userId());
            entity.setUsername(event.username());
            entity.setAction(event.action());
            entity.setTargetType(event.targetType());
            entity.setTargetName(event.targetName());
            entity.setIp(event.ip());
            entity.setCreatedAt(event.createdAt());
            operationLogMapper.insert(entity);
        } catch (Exception ex) {
            log.warn("操作日志落库失败：{}", event, ex);
        }
    }
}

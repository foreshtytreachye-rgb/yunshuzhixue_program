package com.yunshu.zhixue.modules.system.service;

import com.yunshu.zhixue.common.util.WebRequestUtils;
import com.yunshu.zhixue.modules.system.dto.OperationLogEvent;
import com.yunshu.zhixue.security.SecurityUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

/** 操作日志事件发布：请求线程采集用户与 IP，异步监听器落库。 */
@Service
public class OperationLogPublisher {

    private final ApplicationEventPublisher eventPublisher;

    public OperationLogPublisher(ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
    }

    public void publishCurrent(String action, String targetType, String targetName) {
        SecurityUtils.currentUser().ifPresent(user ->
                publish(user.id(), user.account(), action, targetType, targetName));
    }

    public void publish(Long userId, String username, String action, String targetType, String targetName) {
        eventPublisher.publishEvent(new OperationLogEvent(
                userId,
                username,
                action,
                targetType,
                targetName,
                WebRequestUtils.clientIp(),
                LocalDateTime.now(ZoneOffset.UTC)));
    }
}

package com.yunshu.zhixue.modules.system.aspect;

import com.yunshu.zhixue.modules.system.annotation.OperationLogRecord;
import com.yunshu.zhixue.modules.system.service.OperationLogPublisher;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.expression.BeanFactoryResolver;
import org.springframework.context.expression.MethodBasedEvaluationContext;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.expression.ExpressionParser;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;

/** 操作日志切面：方法成功返回后发布事件（异步落库）。 */
@Aspect
@Component
public class OperationLogAspect {

    private final OperationLogPublisher publisher;
    private final ConfigurableApplicationContext applicationContext;
    private final ExpressionParser expressionParser = new SpelExpressionParser();
    private final DefaultParameterNameDiscoverer parameterNameDiscoverer = new DefaultParameterNameDiscoverer();

    public OperationLogAspect(OperationLogPublisher publisher, ConfigurableApplicationContext applicationContext) {
        this.publisher = publisher;
        this.applicationContext = applicationContext;
    }

    @Around("@annotation(record)")
    public Object around(ProceedingJoinPoint joinPoint, OperationLogRecord record) throws Throwable {
        Object result = joinPoint.proceed();
        String targetName = resolveTargetName(joinPoint, record);
        publisher.publishCurrent(record.action(), record.targetType(), targetName);
        return result;
    }

    private String resolveTargetName(ProceedingJoinPoint joinPoint, OperationLogRecord record) {
        String expression = record.targetName();
        if (expression == null || expression.isBlank()) {
            return record.targetType();
        }
        try {
            MethodSignature signature = (MethodSignature) joinPoint.getSignature();
            Method method = signature.getMethod();
            MethodBasedEvaluationContext context = new MethodBasedEvaluationContext(
                    null, method, joinPoint.getArgs(), parameterNameDiscoverer);
            context.setBeanResolver(new BeanFactoryResolver(applicationContext));
            Object value = expressionParser.parseExpression(expression).getValue(context);
            return value == null ? record.targetType() : String.valueOf(value);
        } catch (Exception ex) {
            return record.targetType();
        }
    }
}

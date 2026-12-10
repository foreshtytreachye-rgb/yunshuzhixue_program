package com.yunshu.zhixue.modules.system.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 操作日志埋点（04 §5.11）：仅标注在管理端写操作上。 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface OperationLogRecord {

    /** 操作动作：登录/登出/新增/修改/删除/禁用启用/导出/其他。 */
    String action();

    /** 操作对象类型（中文枚举）。 */
    String targetType();

    /** 操作对象描述，支持 SpEL（如 #request.username、#id）。 */
    String targetName() default "";
}

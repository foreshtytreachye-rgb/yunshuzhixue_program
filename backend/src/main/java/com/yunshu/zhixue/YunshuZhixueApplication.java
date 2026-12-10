package com.yunshu.zhixue;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 云枢智学 · 后端启动类。
 *
 * <p>模块边界见 docs/design/02.整体架构设计.md §4.3：
 * 单库、模块化单体，模块间单向依赖，禁止跨模块直连 Mapper。</p>
 */
@EnableAsync
@ConfigurationPropertiesScan
@SpringBootApplication
@MapperScan(basePackages = "com.yunshu.zhixue.modules", annotationClass = org.apache.ibatis.annotations.Mapper.class)
public class YunshuZhixueApplication {

    public static void main(String[] args) {
        SpringApplication.run(YunshuZhixueApplication.class, args);
    }
}

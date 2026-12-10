package com.yunshu.zhixue.config.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** MinIO 对象存储配置（S3 兼容，经 StorageService 抽象后可切换云存储）。 */
@ConfigurationProperties(prefix = "app.storage.minio")
public record MinioProperties(String endpoint, String accessKey, String secretKey, String bucket) {
}

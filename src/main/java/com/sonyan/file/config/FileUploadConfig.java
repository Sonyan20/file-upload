package com.sonyan.file.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 文件上传配置类
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "file.upload")
public class FileUploadConfig {

    /**
     * 本地存储配置
     */
    private LocalConfig local = new LocalConfig();

    /**
     * OSS配置
     */
    private OssConfig oss = new OssConfig();

    /**
     * MinIO配置
     */
    private MinioConfig minio = new MinioConfig();

    /**
     * 分片大小（字节），默认5MB
     */
    private Long chunkSize = 5 * 1024 * 1024L;

    @Data
    public static class LocalConfig {
        /**
         * 本地文件上传路径
         */
        private String uploadPath = "./uploads/files";

        /**
         * 分片文件存储路径
         */
        private String chunkPath = "./uploads/chunks";

        /**
         * 文件访问基础URL
         */
        private String baseUrl = "http://localhost:8080/files";
    }

    @Data
    public static class OssConfig {
        /**
         * OSS endpoint
         */
        private String endpoint;

        /**
         * OSS accessKeyId
         */
        private String accessKeyId;

        /**
         * OSS accessKeySecret
         */
        private String accessKeySecret;

        /**
         * OSS bucket名称
         */
        private String bucketName;

        /**
         * OSS文件访问基础URL（可选，如果配置了自定义域名）
         */
        private String baseUrl;
    }

    @Data
    public static class MinioConfig {
        /**
         * MinIO 服务地址，如 http://localhost:9000
         */
        private String endpoint;

        /**
         * MinIO 访问密钥
         */
        private String accessKey;

        /**
         * MinIO 密钥
         */
        private String secretKey;

        /**
         * MinIO bucket 名称
         */
        private String bucketName;

        /**
         * 文件访问基础URL（可选，用于生成文件访问链接）
         */
        private String baseUrl;
    }
}

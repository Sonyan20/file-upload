package com.sonyan.file.dto;

import lombok.Data;

/**
 * 检查文件DTO（用于秒传和断点续传）
 */
@Data
public class CheckFileDTO {
    /**
     * 文件hash（MD5）
     */
    private String fileHash;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 文件大小
     */
    private Long fileSize;

    /**
     * 存储类型：local-本地，oss-OSS
     */
    private String storageType;
}

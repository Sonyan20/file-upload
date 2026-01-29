package com.sonyan.file.dto;

import lombok.Data;

/**
 * 合并文件DTO
 */
@Data
public class MergeFileDTO {
    /**
     * 文件hash（MD5）
     */
    private String fileHash;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 文件总大小
     */
    private Long fileSize;

    /**
     * 总分片数
     */
    private Integer totalChunks;

    /**
     * 存储类型：local-本地，oss-OSS
     */
    private String storageType;
}

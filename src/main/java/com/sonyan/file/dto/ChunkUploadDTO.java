package com.sonyan.file.dto;

import lombok.Data;
import org.springframework.web.multipart.MultipartFile;

/**
 * 分片上传DTO
 */
@Data
public class ChunkUploadDTO {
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
     * 当前分片索引
     */
    private Integer chunkIndex;

    /**
     * 分片大小
     */
    private Long chunkSize;

    /**
     * 总分片数
     */
    private Integer totalChunks;

    /**
     * 存储类型：local-本地，oss-OSS
     */
    private String storageType;

    /**
     * 分片文件
     */
    private MultipartFile chunk;
}

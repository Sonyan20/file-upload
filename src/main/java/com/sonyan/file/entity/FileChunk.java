package com.sonyan.file.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 文件分片实体类
 */
@Data
@TableName("file_chunk")
public class FileChunk {
    /**
     * 主键ID
     */
    @TableId(type = IdType.AUTO)
    private Long id;

    /**
     * 文件唯一标识（MD5）
     */
    private String fileHash;

    /**
     * 文件名
     */
    private String fileName;

    /**
     * 文件总大小（字节）
     */
    private Long fileSize;

    /**
     * 分片索引（从0开始）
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
     * 分片文件路径（本地或OSS）
     */
    private String chunkPath;

    /**
     * 存储类型：local-本地，oss-OSS
     */
    private String storageType;

    /**
     * 上传状态：0-未完成，1-已完成
     */
    private Integer status;

    /**
     * 创建时间
     */
    private LocalDateTime createTime;

    /**
     * 更新时间
     */
    private LocalDateTime updateTime;
}

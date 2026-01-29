package com.sonyan.file.dto;

import lombok.Data;

import java.util.List;

/**
 * 检查文件结果DTO
 */
@Data
public class CheckFileResult {
    /**
     * 是否需要上传：true-需要，false-不需要（秒传）
     */
    private Boolean needUpload;

    /**
     * 已上传的分片索引列表（用于断点续传）
     */
    private List<Integer> uploadedChunks;

    /**
     * 文件URL（如果秒传成功）
     */
    private String fileUrl;
}

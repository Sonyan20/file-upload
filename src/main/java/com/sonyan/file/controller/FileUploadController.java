package com.sonyan.file.controller;

import com.sonyan.file.dto.*;
import com.sonyan.file.service.FileUploadService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

/**
 * 文件上传控制器
 */
@Slf4j
@RestController
@RequestMapping("/api/file")
@CrossOrigin(origins = "*")
public class FileUploadController {

    @Autowired
    private FileUploadService fileUploadService;

    /**
     * 检查文件（秒传和断点续传）
     */
    @PostMapping("/check")
    public ApiResponse<CheckFileResult> checkFile(@RequestBody CheckFileDTO checkFileDTO) {
        try {
            CheckFileResult result = fileUploadService.checkFile(checkFileDTO);
            return ApiResponse.success(result);
        } catch (Exception e) {
            log.error("检查文件失败", e);
            return ApiResponse.error("检查文件失败: " + e.getMessage());
        }
    }

    /**
     * 上传分片
     */
    @PostMapping("/chunk")
    public ApiResponse<Void> uploadChunk(
            @RequestParam("fileHash") String fileHash,
            @RequestParam("fileName") String fileName,
            @RequestParam("fileSize") Long fileSize,
            @RequestParam("chunkIndex") Integer chunkIndex,
            @RequestParam("chunkSize") Long chunkSize,
            @RequestParam("totalChunks") Integer totalChunks,
            @RequestParam("storageType") String storageType,
            @RequestParam("chunk") MultipartFile chunk) {
        try {
            ChunkUploadDTO chunkUploadDTO = new ChunkUploadDTO();
            chunkUploadDTO.setFileHash(fileHash);
            chunkUploadDTO.setFileName(fileName);
            chunkUploadDTO.setFileSize(fileSize);
            chunkUploadDTO.setChunkIndex(chunkIndex);
            chunkUploadDTO.setChunkSize(chunkSize);
            chunkUploadDTO.setTotalChunks(totalChunks);
            chunkUploadDTO.setStorageType(storageType);
            chunkUploadDTO.setChunk(chunk);

            fileUploadService.uploadChunk(chunkUploadDTO);
            return ApiResponse.success("分片上传成功");
        } catch (Exception e) {
            log.error("分片上传失败", e);
            return ApiResponse.error("分片上传失败: " + e.getMessage());
        }
    }

    /**
     * 合并文件
     */
    @PostMapping("/merge")
    public ApiResponse<String> mergeFile(@RequestBody MergeFileDTO mergeFileDTO) {
        try {
            String fileUrl = fileUploadService.mergeFile(mergeFileDTO);
            return ApiResponse.success("文件合并成功", fileUrl);
        } catch (Exception e) {
            log.error("文件合并失败", e);
            return ApiResponse.error("文件合并失败: " + e.getMessage());
        }
    }
}

package com.sonyan.file.service;

import com.sonyan.file.dto.CheckFileDTO;
import com.sonyan.file.dto.CheckFileResult;
import com.sonyan.file.dto.ChunkUploadDTO;
import com.sonyan.file.dto.MergeFileDTO;
import com.sonyan.file.entity.FileChunk;
import com.sonyan.file.entity.FileRecord;
import com.sonyan.file.mapper.FileChunkMapper;
import com.sonyan.file.mapper.FileRecordMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文件上传业务服务
 */
@Slf4j
@Service
public class FileUploadService {

    @Autowired
    private FileRecordMapper fileRecordMapper;

    @Autowired
    private FileChunkMapper fileChunkMapper;

    @Autowired
    @Qualifier("localFileStorageService")
    private FileStorageService localFileStorageService;

    @Autowired
    @Qualifier("ossFileStorageService")
    private FileStorageService ossFileStorageService;

    @Autowired
    @Qualifier("minioFileStorageService")
    private FileStorageService minioFileStorageService;

    /**
     * 检查文件（秒传和断点续传）
     */
    public CheckFileResult checkFile(CheckFileDTO checkFileDTO) {
        CheckFileResult result = new CheckFileResult();
        result.setNeedUpload(true);
        result.setUploadedChunks(List.of());

        try {
            // 验证输入参数
            if (checkFileDTO == null || checkFileDTO.getFileHash() == null || checkFileDTO.getFileHash().isEmpty()) {
                log.warn("检查文件参数无效: {}", checkFileDTO);
                return result;
            }

            String storageType = checkFileDTO.getStorageType();
            if (storageType == null || storageType.isEmpty()) {
                storageType = "local"; // 默认使用本地存储
            }

            FileStorageService storageService = getStorageService(storageType);

            // 检查文件是否已存在（秒传）
            try {
                FileRecord fileRecord = fileRecordMapper.selectOne(
                        new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<FileRecord>()
                                .eq(FileRecord::getFileHash, checkFileDTO.getFileHash())
                                .eq(FileRecord::getStorageType, storageType)
                                .eq(FileRecord::getStatus, 1)
                );

                if (fileRecord != null && storageService.fileExists(fileRecord.getFilePath())) {
                    // 文件已存在，秒传成功
                    result.setNeedUpload(false);
                    result.setFileUrl(fileRecord.getFileUrl());
                    log.info("秒传成功: fileHash={}, fileName={}", checkFileDTO.getFileHash(), checkFileDTO.getFileName());
                    return result;
                }
            } catch (Exception e) {
                log.error("检查文件记录失败: fileHash={}", checkFileDTO.getFileHash(), e);
                // 继续执行，不中断流程
            }

            // 检查已上传的分片（断点续传）
            try {
                List<Integer> uploadedChunks = fileChunkMapper.selectUploadedChunkIndexes(
                        checkFileDTO.getFileHash(),
                        storageType
                );
                result.setUploadedChunks(uploadedChunks != null ? uploadedChunks : List.of());
            } catch (Exception e) {
                log.error("检查已上传分片失败: fileHash={}", checkFileDTO.getFileHash(), e);
                result.setUploadedChunks(List.of());
            }

            return result;
        } catch (Exception e) {
            log.error("检查文件异常: fileHash={}", checkFileDTO != null ? checkFileDTO.getFileHash() : "null", e);
            // 返回默认值，确保可以继续上传
            return result;
        }
    }

    /**
     * 上传分片
     */
    @Transactional
    public void uploadChunk(ChunkUploadDTO chunkUploadDTO) throws Exception {
        FileStorageService storageService = getStorageService(chunkUploadDTO.getStorageType());

        // 检查分片是否已上传
        if (storageService.chunkExists(chunkUploadDTO.getFileHash(), chunkUploadDTO.getChunkIndex())) {
            log.info("分片已存在，跳过上传: fileHash={}, chunkIndex={}",
                    chunkUploadDTO.getFileHash(), chunkUploadDTO.getChunkIndex());
            return;
        }

        // 上传分片
        String chunkPath = storageService.uploadChunk(
                chunkUploadDTO.getFileHash(),
                chunkUploadDTO.getChunkIndex(),
                chunkUploadDTO.getChunk()
        );

        // 保存分片记录
        FileChunk fileChunk = new FileChunk();
        fileChunk.setFileHash(chunkUploadDTO.getFileHash());
        fileChunk.setFileName(chunkUploadDTO.getFileName());
        fileChunk.setFileSize(chunkUploadDTO.getFileSize());
        fileChunk.setChunkIndex(chunkUploadDTO.getChunkIndex());
        fileChunk.setChunkSize(chunkUploadDTO.getChunkSize());
        fileChunk.setTotalChunks(chunkUploadDTO.getTotalChunks());
        fileChunk.setChunkPath(chunkPath);
        fileChunk.setStorageType(chunkUploadDTO.getStorageType());
        fileChunk.setStatus(1);
        fileChunk.setCreateTime(LocalDateTime.now());
        fileChunk.setUpdateTime(LocalDateTime.now());

        fileChunkMapper.insert(fileChunk);
        log.info("分片上传完成: fileHash={}, chunkIndex={}", chunkUploadDTO.getFileHash(), chunkUploadDTO.getChunkIndex());
    }

    /**
     * 合并文件
     */
    @Transactional
    public String mergeFile(MergeFileDTO mergeFileDTO) throws Exception {
        FileStorageService storageService = getStorageService(mergeFileDTO.getStorageType());

        // 检查所有分片是否都已上传
        List<Integer> uploadedChunks = fileChunkMapper.selectUploadedChunkIndexes(
                mergeFileDTO.getFileHash(),
                mergeFileDTO.getStorageType()
        );

        if (uploadedChunks.size() != mergeFileDTO.getTotalChunks()) {
            throw new RuntimeException("分片未全部上传完成，无法合并");
        }

        // 合并分片
        String filePath = storageService.mergeChunks(
                mergeFileDTO.getFileHash(),
                mergeFileDTO.getFileName(),
                mergeFileDTO.getTotalChunks()
        );

        // 获取文件URL
        String fileUrl = storageService.getFileUrl(filePath);

        // 保存文件记录
        FileRecord fileRecord = new FileRecord();
        fileRecord.setFileHash(mergeFileDTO.getFileHash());
        fileRecord.setFileName(mergeFileDTO.getFileName());
        fileRecord.setFileSize(mergeFileDTO.getFileSize());
        fileRecord.setFilePath(filePath);
        fileRecord.setFileUrl(fileUrl);
        fileRecord.setStorageType(mergeFileDTO.getStorageType());
        fileRecord.setStatus(1);
        fileRecord.setCreateTime(LocalDateTime.now());
        fileRecord.setUpdateTime(LocalDateTime.now());

        fileRecordMapper.insert(fileRecord);

        // 删除分片记录（可选，也可以保留用于断点续传）
//        fileChunkMapper.delete(
//                new LambdaQueryWrapper<FileChunk>()
//                        .eq(FileChunk::getFileHash, mergeFileDTO.getFileHash())
//                        .eq(FileChunk::getStorageType, mergeFileDTO.getStorageType())
//        );

        log.info("文件合并完成: fileHash={}, fileName={}, url={}", mergeFileDTO.getFileHash(), mergeFileDTO.getFileName(), fileUrl);
        return fileUrl;
    }

    /**
     * 根据存储类型获取存储服务
     */
    private FileStorageService getStorageService(String storageType) {
        if ("oss".equalsIgnoreCase(storageType)) {
            return ossFileStorageService;
        }
        if ("minio".equalsIgnoreCase(storageType)) {
            return minioFileStorageService;
        }
        return localFileStorageService;
    }
}

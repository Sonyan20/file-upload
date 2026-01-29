package com.sonyan.file.service.impl;

import com.aliyun.oss.OSS;
import com.aliyun.oss.OSSClientBuilder;
import com.aliyun.oss.model.*;
import com.sonyan.file.config.FileUploadConfig;
import com.sonyan.file.service.FileStorageService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

/**
 * OSS文件存储服务实现
 */
@Slf4j
@Service("ossFileStorageService")
public class OssFileStorageService implements FileStorageService {

    @Autowired
    private FileUploadConfig fileUploadConfig;

    private OSS getOssClient() {
        FileUploadConfig.OssConfig ossConfig = fileUploadConfig.getOss();
        return new OSSClientBuilder().build(
                ossConfig.getEndpoint(),
                ossConfig.getAccessKeyId(),
                ossConfig.getAccessKeySecret()
        );
    }

    @Override
    public String uploadChunk(String fileHash, Integer chunkIndex, MultipartFile chunk) throws Exception {
        OSS ossClient = getOssClient();
        try {
            String bucketName = fileUploadConfig.getOss().getBucketName();
            String chunkKey = getChunkKey(fileHash, chunkIndex);

            // 上传分片到OSS
            PutObjectRequest putObjectRequest = new PutObjectRequest(
                    bucketName,
                    chunkKey,
                    chunk.getInputStream()
            );
            ossClient.putObject(putObjectRequest);

            log.info("OSS分片上传成功: fileHash={}, chunkIndex={}, key={}", fileHash, chunkIndex, chunkKey);
            return chunkKey;
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public String mergeChunks(String fileHash, String fileName, Integer totalChunks) throws Exception {
        OSS ossClient = getOssClient();
        try {
            String bucketName = fileUploadConfig.getOss().getBucketName();
            String finalKey = getFinalKey(fileHash, fileName);

            // 准备分片列表
            List<PartETag> partETags = new ArrayList<>();
            InitiateMultipartUploadRequest initiateRequest = new InitiateMultipartUploadRequest(bucketName, finalKey);
            InitiateMultipartUploadResult initiateResult = ossClient.initiateMultipartUpload(initiateRequest);
            String uploadId = initiateResult.getUploadId();

            try {
                // 使用UploadPartCopy方式合并分片（更高效）
                for (int i = 0; i < totalChunks; i++) {
                    String chunkKey = getChunkKey(fileHash, i);
                    
                    // 获取分片对象信息
                    ObjectMetadata chunkMetadata = ossClient.getObjectMetadata(bucketName, chunkKey);
                    long chunkSize = chunkMetadata.getContentLength();

                    // 使用UploadPartCopyRequest将已存在的分片复制到分片上传任务中
                    UploadPartCopyRequest uploadPartCopyRequest = new UploadPartCopyRequest(
                            bucketName, finalKey, uploadId, String.valueOf(i + 1));
                    uploadPartCopyRequest.setSourceBucketName(bucketName);
                    uploadPartCopyRequest.setSourceKey(chunkKey);
                    uploadPartCopyRequest.setBeginIndex(0L);
                    uploadPartCopyRequest.setPartSize(chunkSize); // 复制整个分片

                    UploadPartCopyResult uploadPartCopyResult = ossClient.uploadPartCopy(uploadPartCopyRequest);
                    partETags.add(uploadPartCopyResult.getPartETag());
                }

                // 完成分片上传
                CompleteMultipartUploadRequest completeRequest = new CompleteMultipartUploadRequest(
                        bucketName,
                        finalKey,
                        uploadId,
                        partETags
                );
                ossClient.completeMultipartUpload(completeRequest);

                // 删除所有分片
                for (int i = 0; i < totalChunks; i++) {
                    String chunkKey = getChunkKey(fileHash, i);
                    ossClient.deleteObject(bucketName, chunkKey);
                }

                log.info("OSS文件合并成功: fileHash={}, fileName={}, key={}", fileHash, fileName, finalKey);
                return finalKey;
            } catch (Exception e) {
                // 取消分片上传
                AbortMultipartUploadRequest abortRequest = new AbortMultipartUploadRequest(
                        bucketName,
                        finalKey,
                        uploadId
                );
                ossClient.abortMultipartUpload(abortRequest);
                throw e;
            }
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public boolean chunkExists(String fileHash, Integer chunkIndex) {
        OSS ossClient = getOssClient();
        try {
            String bucketName = fileUploadConfig.getOss().getBucketName();
            String chunkKey = getChunkKey(fileHash, chunkIndex);
            return ossClient.doesObjectExist(bucketName, chunkKey);
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public String getFileUrl(String filePath) {
        FileUploadConfig.OssConfig ossConfig = fileUploadConfig.getOss();
        String baseUrl = ossConfig.getBaseUrl();
        if (baseUrl != null && !baseUrl.isEmpty()) {
            return baseUrl + "/" + filePath;
        }
        // 如果没有配置baseUrl，使用OSS的默认URL格式
        return String.format("https://%s.%s/%s",
                ossConfig.getBucketName(),
                ossConfig.getEndpoint().replace("https://", "").replace("http://", ""),
                filePath);
    }

    @Override
    public void deleteChunk(String fileHash, Integer chunkIndex) throws Exception {
        OSS ossClient = getOssClient();
        try {
            String bucketName = fileUploadConfig.getOss().getBucketName();
            String chunkKey = getChunkKey(fileHash, chunkIndex);
            ossClient.deleteObject(bucketName, chunkKey);
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public void deleteFile(String filePath) throws Exception {
        OSS ossClient = getOssClient();
        try {
            String bucketName = fileUploadConfig.getOss().getBucketName();
            ossClient.deleteObject(bucketName, filePath);
        } finally {
            ossClient.shutdown();
        }
    }

    @Override
    public boolean fileExists(String filePath) {
        OSS ossClient = getOssClient();
        try {
            String bucketName = fileUploadConfig.getOss().getBucketName();
            return ossClient.doesObjectExist(bucketName, filePath);
        } finally {
            ossClient.shutdown();
        }
    }

    /**
     * 获取分片在OSS中的key
     */
    private String getChunkKey(String fileHash, Integer chunkIndex) {
        return "chunks/" + fileHash + "/" + chunkIndex + ".chunk";
    }

    /**
     * 获取最终文件在OSS中的key
     */
    private String getFinalKey(String fileHash, String fileName) {
        String fileExtension = getFileExtension(fileName);
        String finalFileName = fileHash + (fileExtension.isEmpty() ? "" : "." + fileExtension);
        return "files/" + finalFileName;
    }

    /**
     * 获取文件扩展名
     */
    private String getFileExtension(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return "";
        }
        int lastDotIndex = fileName.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(lastDotIndex + 1);
    }
}

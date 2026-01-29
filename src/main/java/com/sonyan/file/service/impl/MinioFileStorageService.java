package com.sonyan.file.service.impl;

import com.sonyan.file.config.FileUploadConfig;
import com.sonyan.file.service.FileStorageService;
import io.minio.*;
import io.minio.http.Method;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * MinIO 文件存储服务实现
 */
@Slf4j
@Service("minioFileStorageService")
public class MinioFileStorageService implements FileStorageService {

    @Autowired
    private FileUploadConfig fileUploadConfig;

    private MinioClient getMinioClient() {
        FileUploadConfig.MinioConfig minioConfig = fileUploadConfig.getMinio();
        return MinioClient.builder()
                .endpoint(minioConfig.getEndpoint())
                .credentials(minioConfig.getAccessKey(), minioConfig.getSecretKey())
                .build();
    }

    @Override
    public String uploadChunk(String fileHash, Integer chunkIndex, MultipartFile chunk) throws Exception {
        MinioClient minioClient = getMinioClient();
        String bucketName = fileUploadConfig.getMinio().getBucketName();
        String chunkKey = getChunkKey(fileHash, chunkIndex);

        ensureBucketExists(minioClient, bucketName);

        try (InputStream inputStream = chunk.getInputStream()) {
            minioClient.putObject(
                    PutObjectArgs.builder()
                            .bucket(bucketName)
                            .object(chunkKey)
                            .stream(inputStream, chunk.getSize(), -1)
                            .contentType(chunk.getContentType())
                            .build()
            );
        }

        log.info("MinIO分片上传成功: fileHash={}, chunkIndex={}, key={}", fileHash, chunkIndex, chunkKey);
        return chunkKey;
    }

    @Override
    public String mergeChunks(String fileHash, String fileName, Integer totalChunks) throws Exception {
        MinioClient minioClient = getMinioClient();
        String bucketName = fileUploadConfig.getMinio().getBucketName();
        String finalKey = getFinalKey(fileHash, fileName);

        ensureBucketExists(minioClient, bucketName);

        List<ComposeSource> sources = new ArrayList<>();
        for (int i = 0; i < totalChunks; i++) {
            String chunkKey = getChunkKey(fileHash, i);
            sources.add(
                    ComposeSource.builder()
                            .bucket(bucketName)
                            .object(chunkKey)
                            .build()
            );
        }

        minioClient.composeObject(
                ComposeObjectArgs.builder()
                        .bucket(bucketName)
                        .object(finalKey)
                        .sources(sources)
                        .build()
        );

        // 删除所有分片
        for (int i = 0; i < totalChunks; i++) {
            String chunkKey = getChunkKey(fileHash, i);
            minioClient.removeObject(
                    RemoveObjectArgs.builder()
                            .bucket(bucketName)
                            .object(chunkKey)
                            .build()
            );
        }

        log.info("MinIO文件合并成功: fileHash={}, fileName={}, key={}", fileHash, fileName, finalKey);
        return finalKey;
    }

    @Override
    public boolean chunkExists(String fileHash, Integer chunkIndex) {
        MinioClient minioClient = getMinioClient();
        String bucketName = fileUploadConfig.getMinio().getBucketName();
        String chunkKey = getChunkKey(fileHash, chunkIndex);
        try {
            minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(bucketName)
                            .object(chunkKey)
                            .build()
            );
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    @Override
    public String getFileUrl(String filePath) {
        FileUploadConfig.MinioConfig minioConfig = fileUploadConfig.getMinio();
        String baseUrl = minioConfig.getBaseUrl();
        if (baseUrl != null && !baseUrl.isEmpty()) {
            return baseUrl.endsWith("/") ? baseUrl + filePath : baseUrl + "/" + filePath;
        }
        // 未配置 baseUrl 时生成预签名 URL（7天有效）
        try {
            MinioClient minioClient = getMinioClient();
            return minioClient.getPresignedObjectUrl(
                    GetPresignedObjectUrlArgs.builder()
                            .method(Method.GET)
                            .bucket(minioConfig.getBucketName())
                            .object(filePath)
                            .expiry(7, TimeUnit.DAYS)
                            .build()
            );
        } catch (Exception e) {
            log.warn("生成MinIO预签名URL失败: {}", e.getMessage());
            return "";
        }
    }

    @Override
    public void deleteChunk(String fileHash, Integer chunkIndex) throws Exception {
        MinioClient minioClient = getMinioClient();
        String bucketName = fileUploadConfig.getMinio().getBucketName();
        String chunkKey = getChunkKey(fileHash, chunkIndex);
        minioClient.removeObject(
                RemoveObjectArgs.builder()
                        .bucket(bucketName)
                        .object(chunkKey)
                        .build()
        );
    }

    @Override
    public void deleteFile(String filePath) throws Exception {
        MinioClient minioClient = getMinioClient();
        String bucketName = fileUploadConfig.getMinio().getBucketName();
        minioClient.removeObject(
                RemoveObjectArgs.builder()
                        .bucket(bucketName)
                        .object(filePath)
                        .build()
        );
    }

    @Override
    public boolean fileExists(String filePath) {
        MinioClient minioClient = getMinioClient();
        String bucketName = fileUploadConfig.getMinio().getBucketName();
        try {
            minioClient.statObject(
                    StatObjectArgs.builder()
                            .bucket(bucketName)
                            .object(filePath)
                            .build()
            );
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void ensureBucketExists(MinioClient minioClient, String bucketName) throws Exception {
        boolean found = minioClient.bucketExists(
                BucketExistsArgs.builder().bucket(bucketName).build()
        );
        if (!found) {
            minioClient.makeBucket(
                    MakeBucketArgs.builder().bucket(bucketName).build()
            );
            log.info("MinIO bucket 已创建: {}", bucketName);
        }
    }

    private String getChunkKey(String fileHash, Integer chunkIndex) {
        return "chunks/" + fileHash + "/" + chunkIndex + ".chunk";
    }

    private String getFinalKey(String fileHash, String fileName) {
        String fileExtension = getFileExtension(fileName);
        String finalFileName = fileHash + (fileExtension.isEmpty() ? "" : "." + fileExtension);
        return "files/" + finalFileName;
    }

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

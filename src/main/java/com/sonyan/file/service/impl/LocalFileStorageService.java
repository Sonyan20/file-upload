package com.sonyan.file.service.impl;

import com.sonyan.file.config.FileUploadConfig;
import com.sonyan.file.service.FileStorageService;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FileUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * 本地文件存储服务实现
 */
@Slf4j
@Service("localFileStorageService")
public class LocalFileStorageService implements FileStorageService {

    @Autowired
    private FileUploadConfig fileUploadConfig;

    @Override
    public String uploadChunk(String fileHash, Integer chunkIndex, MultipartFile chunk) throws Exception {
        String chunkDir = getChunkDir(fileHash);
        Path chunkDirPath = Paths.get(chunkDir);
        if (!Files.exists(chunkDirPath)) {
            Files.createDirectories(chunkDirPath);
        }

        String chunkFileName = chunkIndex + ".chunk";
        Path chunkFilePath = chunkDirPath.resolve(chunkFileName);

        // 保存分片文件
        chunk.transferTo(chunkFilePath.toFile());
        log.info("分片上传成功: fileHash={}, chunkIndex={}, path={}", fileHash, chunkIndex, chunkFilePath);

        return chunkFilePath.toAbsolutePath().toString();
    }

    @Override
    public String mergeChunks(String fileHash, String fileName, Integer totalChunks) throws Exception {
        String chunkDir = getChunkDir(fileHash);
        Path chunkDirPath = Paths.get(chunkDir).toAbsolutePath();

        // 创建最终文件目录（使用绝对路径）
        String finalDir = fileUploadConfig.getLocal().getUploadPath();
        Path finalDirPath = getAbsolutePath(finalDir);
        if (!Files.exists(finalDirPath)) {
            Files.createDirectories(finalDirPath);
        }

        // 生成最终文件路径
        String fileExtension = getFileExtension(fileName);
        String finalFileName = fileHash + (fileExtension.isEmpty() ? "" : "." + fileExtension);
        Path finalFilePath = finalDirPath.resolve(finalFileName);

        // 合并分片
        try (FileOutputStream fos = new FileOutputStream(finalFilePath.toFile());
             BufferedOutputStream bos = new BufferedOutputStream(fos)) {

            for (int i = 0; i < totalChunks; i++) {
                Path chunkFilePath = chunkDirPath.resolve(i + ".chunk");
                if (!Files.exists(chunkFilePath)) {
                    throw new IOException("分片文件不存在: " + chunkFilePath.toAbsolutePath());
                }

                try (FileInputStream fis = new FileInputStream(chunkFilePath.toFile());
                     BufferedInputStream bis = new BufferedInputStream(fis)) {
                    byte[] buffer = new byte[8192];
                    int bytesRead;
                    while ((bytesRead = bis.read(buffer)) != -1) {
                        bos.write(buffer, 0, bytesRead);
                    }
                }
            }
        }

        // 删除分片目录
        FileUtils.deleteDirectory(chunkDirPath.toFile());
        log.info("文件合并成功: fileHash={}, fileName={}, path={}", fileHash, fileName, finalFilePath.toAbsolutePath());

        return finalFilePath.toAbsolutePath().toString();
    }

    @Override
    public boolean chunkExists(String fileHash, Integer chunkIndex) {
        String chunkDir = getChunkDir(fileHash);
        Path chunkFilePath = Paths.get(chunkDir, chunkIndex + ".chunk").toAbsolutePath();
        return Files.exists(chunkFilePath);
    }

    @Override
    public String getFileUrl(String filePath) {
        // 本地文件URL，需要配置访问路径
        String baseUrl = fileUploadConfig.getLocal().getBaseUrl();
        Path path = Paths.get(filePath);
        String relativePath = path.getFileName().toString();
        return baseUrl + "/" + relativePath;
    }

    @Override
    public void deleteChunk(String fileHash, Integer chunkIndex) throws Exception {
        String chunkDir = getChunkDir(fileHash);
        Path chunkFilePath = Paths.get(chunkDir, chunkIndex + ".chunk").toAbsolutePath();
        if (Files.exists(chunkFilePath)) {
            Files.delete(chunkFilePath);
        }
    }

    @Override
    public void deleteFile(String filePath) throws Exception {
        Path path = Paths.get(filePath);
        // 如果路径是绝对路径，直接使用；否则转换为绝对路径
        if (!path.isAbsolute()) {
            String userDir = System.getProperty("user.dir");
            path = Paths.get(userDir, filePath);
        }
        if (Files.exists(path)) {
            Files.delete(path);
        }
    }

    @Override
    public boolean fileExists(String filePath) {
        Path path = Paths.get(filePath);
        // 如果路径是绝对路径，直接使用；否则转换为绝对路径
        if (!path.isAbsolute()) {
            String userDir = System.getProperty("user.dir");
            path = Paths.get(userDir, filePath);
        }
        return Files.exists(path);
    }

    /**
     * 获取分片目录
     */
    private String getChunkDir(String fileHash) {
        String chunkPath = fileUploadConfig.getLocal().getChunkPath();
        // 如果是相对路径，转换为绝对路径（基于用户目录）
        Path chunkPathObj = Paths.get(chunkPath);
        if (!chunkPathObj.isAbsolute()) {
            // 使用用户目录作为基础路径
            String userDir = System.getProperty("user.dir");
            chunkPathObj = Paths.get(userDir, chunkPath);
        }
        return chunkPathObj.resolve(fileHash).toString();
    }
    
    /**
     * 获取绝对路径（用于上传路径和分片路径）
     */
    private Path getAbsolutePath(String relativePath) {
        Path path = Paths.get(relativePath);
        if (!path.isAbsolute()) {
            // 使用用户目录作为基础路径
            String userDir = System.getProperty("user.dir");
            return Paths.get(userDir, relativePath);
        }
        return path;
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

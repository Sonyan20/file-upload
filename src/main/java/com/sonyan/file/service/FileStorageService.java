package com.sonyan.file.service;

import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;

/**
 * 文件存储服务接口
 */
public interface FileStorageService {
    /**
     * 上传分片文件
     * @param fileHash 文件hash
     * @param chunkIndex 分片索引
     * @param chunk 分片文件
     * @return 分片存储路径
     */
    String uploadChunk(String fileHash, Integer chunkIndex, MultipartFile chunk) throws Exception;

    /**
     * 合并分片文件
     * @param fileHash 文件hash
     * @param fileName 文件名
     * @param totalChunks 总分片数
     * @return 合并后的文件路径
     */
    String mergeChunks(String fileHash, String fileName, Integer totalChunks) throws Exception;

    /**
     * 检查分片是否存在
     * @param fileHash 文件hash
     * @param chunkIndex 分片索引
     * @return 是否存在
     */
    boolean chunkExists(String fileHash, Integer chunkIndex);

    /**
     * 获取文件访问URL
     * @param filePath 文件路径
     * @return 访问URL
     */
    String getFileUrl(String filePath);

    /**
     * 删除分片文件
     * @param fileHash 文件hash
     * @param chunkIndex 分片索引
     */
    void deleteChunk(String fileHash, Integer chunkIndex) throws Exception;

    /**
     * 删除文件
     * @param filePath 文件路径
     */
    void deleteFile(String filePath) throws Exception;

    /**
     * 检查文件是否存在
     * @param filePath 文件路径
     * @return 是否存在
     */
    boolean fileExists(String filePath);
}

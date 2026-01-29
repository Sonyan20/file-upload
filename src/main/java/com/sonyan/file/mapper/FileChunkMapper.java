package com.sonyan.file.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sonyan.file.entity.FileChunk;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 文件分片Mapper
 */
@Mapper
public interface FileChunkMapper extends BaseMapper<FileChunk> {
    /**
     * 根据文件hash和存储类型查询已上传的分片索引列表
     */
    List<Integer> selectUploadedChunkIndexes(@Param("fileHash") String fileHash, 
                                             @Param("storageType") String storageType);
}

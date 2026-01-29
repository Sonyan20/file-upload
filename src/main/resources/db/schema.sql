-- 文件上传记录表
CREATE TABLE IF NOT EXISTS `file_record` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `file_hash` VARCHAR(64) NOT NULL COMMENT '文件唯一标识（MD5）',
    `file_name` VARCHAR(255) NOT NULL COMMENT '文件名',
    `file_size` BIGINT NOT NULL COMMENT '文件大小（字节）',
    `file_path` VARCHAR(500) NOT NULL COMMENT '文件路径（本地或OSS）',
    `file_url` VARCHAR(500) NOT NULL COMMENT '文件URL（访问地址）',
    `storage_type` VARCHAR(20) NOT NULL DEFAULT 'local' COMMENT '存储类型：local-本地，oss-OSS',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '上传状态：0-上传中，1-已完成',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_file_hash_storage` (`file_hash`, `storage_type`),
    KEY `idx_file_hash` (`file_hash`),
    KEY `idx_storage_type` (`storage_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件上传记录表';

-- 文件分片表
CREATE TABLE IF NOT EXISTS `file_chunk` (
    `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
    `file_hash` VARCHAR(64) NOT NULL COMMENT '文件唯一标识（MD5）',
    `file_name` VARCHAR(255) NOT NULL COMMENT '文件名',
    `file_size` BIGINT NOT NULL COMMENT '文件总大小（字节）',
    `chunk_index` INT NOT NULL COMMENT '分片索引（从0开始）',
    `chunk_size` BIGINT NOT NULL COMMENT '分片大小',
    `total_chunks` INT NOT NULL COMMENT '总分片数',
    `chunk_path` VARCHAR(500) NOT NULL COMMENT '分片文件路径（本地或OSS）',
    `storage_type` VARCHAR(20) NOT NULL DEFAULT 'local' COMMENT '存储类型：local-本地，oss-OSS',
    `status` TINYINT NOT NULL DEFAULT 0 COMMENT '上传状态：0-未完成，1-已完成',
    `create_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `update_time` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_file_hash_chunk_storage` (`file_hash`, `chunk_index`, `storage_type`),
    KEY `idx_file_hash` (`file_hash`),
    KEY `idx_storage_type` (`storage_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='文件分片表';

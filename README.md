# 大文件分片上传系统

基于 Spring Boot 3.x + MyBatis-Plus + OSS 实现的大文件分片上传、断点续传、秒传功能。

## 功能特性

- ✅ **分片上传**：支持大文件分片上传，默认分片大小为 5MB
- ✅ **断点续传**：上传中断后可以继续上传，自动跳过已上传的分片
- ✅ **秒传功能**：通过文件 MD5 值判断，相同文件直接返回已存在的文件地址
- ✅ **多存储支持**：支持本地存储、阿里云 OSS、MinIO 存储
- ✅ **前端示例**：提供完整的 Vue.js 前端示例

## 技术栈

### 后端
- Spring Boot 3.5.9
- MyBatis-Plus 3.5.9
- MySQL 8.x
- 阿里云 OSS SDK
- MinIO Java SDK

### 前端
- Vue 3
- Axios
- SparkMD5 (用于计算文件 MD5)

## 项目结构

```
file_upload/
├── src/
│   ├── main/
│   │   ├── java/com/sonyan/file/
│   │   │   ├── config/          # 配置类
│   │   │   ├── controller/      # 控制器
│   │   │   ├── dto/             # 数据传输对象
│   │   │   ├── entity/          # 实体类
│   │   │   ├── mapper/          # Mapper 接口
│   │   │   ├── service/         # 服务层
│   │   │   └── util/            # 工具类
│   │   └── resources/
│   │       ├── mapper/           # MyBatis XML 映射文件
│   │       ├── db/              # 数据库脚本
│   │       └── application.properties
│   └── test/
├── frontend/                     # 前端示例
│   └── index.html
└── pom.xml
```

## 快速开始

### 1. 数据库配置

执行 `src/main/resources/db/schema.sql` 创建数据库表：

```sql
-- 创建数据库
CREATE DATABASE IF NOT EXISTS file_upload DEFAULT CHARSET utf8mb4;

-- 执行 schema.sql 中的建表语句
```

### 2. 配置文件

修改 `src/main/resources/application.properties`：

```properties
# 数据库配置
spring.datasource.url=jdbc:mysql://localhost:3306/file_upload?useUnicode=true&characterEncoding=utf8&useSSL=false&serverTimezone=Asia/Shanghai
spring.datasource.username=your-username
spring.datasource.password=your-password

# OSS 配置（如果使用 OSS）
file.upload.oss.endpoint=https://oss-cn-hangzhou.aliyuncs.com
file.upload.oss.access-key-id=your-access-key-id
file.upload.oss.access-key-secret=your-access-key-secret
file.upload.oss.bucket-name=your-bucket-name
file.upload.oss.base-url=https://your-bucket-name.oss-cn-hangzhou.aliyuncs.com

# MinIO 配置（如果使用 MinIO）
file.upload.minio.endpoint=http://localhost:9000
file.upload.minio.access-key=minioadmin
file.upload.minio.secret-key=minioadmin
file.upload.minio.bucket-name=file-upload
file.upload.minio.base-url=http://localhost:9000/file-upload
```

### 3. 运行项目

```bash
# 使用 Maven 运行
mvn spring-boot:run

# 或打包后运行
mvn clean package
java -jar target/file_upload-0.0.1-SNAPSHOT.jar
```

### 4. 前端使用

打开 `frontend/index.html` 在浏览器中访问，或使用 HTTP 服务器：

```bash
# 使用 Python 简单 HTTP 服务器
cd frontend
python -m http.server 8000

# 访问 http://localhost:8000
```

## API 接口

### 1. 检查文件（秒传和断点续传）

**POST** `/api/file/check`

请求体：
```json
{
  "fileHash": "文件MD5值",
  "fileName": "文件名",
  "fileSize": 文件大小,
  "storageType": "local" 或 "oss" 或 "minio"
}
```

响应：
```json
{
  "code": 200,
  "message": "成功",
  "data": {
    "needUpload": true,
    "uploadedChunks": [0, 1, 2],
    "fileUrl": "文件URL（如果秒传成功）"
  }
}
```

### 2. 上传分片

**POST** `/api/file/chunk`

表单数据：
- `fileHash`: 文件MD5值
- `fileName`: 文件名
- `fileSize`: 文件大小
- `chunkIndex`: 分片索引（从0开始）
- `chunkSize`: 分片大小
- `totalChunks`: 总分片数
- `storageType`: 存储类型（local/oss/minio）
- `chunk`: 分片文件

### 3. 合并文件

**POST** `/api/file/merge`

请求体：
```json
{
  "fileHash": "文件MD5值",
  "fileName": "文件名",
  "fileSize": 文件大小,
  "totalChunks": 总分片数,
  "storageType": "local" 或 "oss" 或 "minio"
}
```

响应：
```json
{
  "code": 200,
  "message": "文件合并成功",
  "data": "文件访问URL"
}
```

## 核心功能说明

### 分片上传

1. 前端将大文件按照配置的分片大小（默认 5MB）切分成多个分片
2. 逐个上传分片到服务器
3. 服务器保存每个分片到临时目录（本地）或 OSS
4. 所有分片上传完成后，调用合并接口将分片合并成完整文件

### 断点续传

1. 上传前调用检查接口，获取已上传的分片索引列表
2. 跳过已上传的分片，只上传未完成的分片
3. 所有分片上传完成后合并文件

### 秒传

1. 上传前计算文件的 MD5 值
2. 调用检查接口，查询数据库中是否存在相同 MD5 的文件记录
3. 如果存在且文件确实存在，直接返回文件 URL，无需上传

## 注意事项

1. **OSS 配置**：使用 OSS 存储时，需要正确配置 OSS 的 endpoint、accessKeyId、accessKeySecret 和 bucketName
2. **MinIO 配置**：使用 MinIO 存储时，需先启动 MinIO 服务，并配置 endpoint、accessKey、secretKey、bucketName；MinIO 使用 `composeObject` 服务端合并分片，无需下载再上传
3. **文件大小限制**：默认配置允许上传最大 10GB 的文件，可在 `application.properties` 中调整
4. **分片大小**：默认分片大小为 5MB，可在配置文件中修改 `file.upload.chunk-size`
5. **本地存储路径**：确保应用有权限在配置的路径下创建目录和文件
6. **跨域配置**：前端示例已配置跨域，生产环境建议配置具体的允许域名

## 数据库表说明

### file_record（文件记录表）
存储已上传完成的文件信息，用于秒传功能。

### file_chunk（文件分片表）
存储分片上传信息，用于断点续传功能。

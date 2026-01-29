const { createApp } = Vue;

createApp({
    data() {
        return {
            storageType: 'local',
            isDragover: false,
            files: [],
            apiBaseUrl: 'http://localhost:8080/api/file',
            chunkSize: 5 * 1024 * 1024, // 5MB
        };
    },
    methods: {
        triggerFileInput() {
            this.$refs.fileInput.click();
        },
        handleFileSelect(event) {
            const selectedFiles = Array.from(event.target.files);
            selectedFiles.forEach(file => this.addFile(file));
            event.target.value = '';
        },
        handleDrop(event) {
            this.isDragover = false;
            const droppedFiles = Array.from(event.dataTransfer.files);
            droppedFiles.forEach(file => this.addFile(file));
        },
        addFile(file) {
            const fileId = Date.now() + Math.random();
            this.files.push({
                id: fileId,
                name: file.name,
                size: file.size,
                file: file,
                status: 'waiting',
                progress: 0,
                uploadedChunks: 0,
                totalChunks: Math.ceil(file.size / this.chunkSize),
                hash: null,
                url: null
            });
            this.uploadFile(this.files[this.files.length - 1]);
        },
        async uploadFile(fileItem) {
            try {
                fileItem.status = 'uploading';
                
                // 计算文件MD5
                if (!fileItem.hash) {
                    fileItem.hash = await this.calculateFileHash(fileItem.file);
                }

                // 检查文件（秒传和断点续传）
                const checkResult = await this.checkFile(fileItem);
                
                if (!checkResult.needUpload) {
                    // 秒传成功
                    fileItem.status = 'success';
                    fileItem.progress = 100;
                    fileItem.url = checkResult.fileUrl;
                    return;
                }

                // 获取已上传的分片（断点续传）
                const uploadedChunks = checkResult.uploadedChunks || [];
                fileItem.uploadedChunks = uploadedChunks.length;

                // 上传分片
                await this.uploadChunks(fileItem, uploadedChunks);

                // 合并文件
                const fileUrl = await this.mergeFile(fileItem);
                fileItem.status = 'success';
                fileItem.progress = 100;
                fileItem.url = fileUrl;
            } catch (error) {
                console.error('上传失败:', error);
                fileItem.status = 'error';
                alert('上传失败: ' + error.message);
            }
        },
        async calculateFileHash(file) {
            return new Promise((resolve, reject) => {
                const spark = new SparkMD5.ArrayBuffer();
                const fileReader = new FileReader();
                const chunkSize = 2 * 1024 * 1024; // 2MB chunks for hashing
                const chunks = Math.ceil(file.size / chunkSize);
                let currentChunk = 0;

                fileReader.onload = function(e) {
                    spark.append(e.target.result);
                    currentChunk++;

                    if (currentChunk < chunks) {
                        loadNext();
                    } else {
                        resolve(spark.end());
                    }
                };

                fileReader.onerror = function() {
                    reject(new Error('文件读取失败'));
                };

                function loadNext() {
                    const start = currentChunk * chunkSize;
                    const end = Math.min(start + chunkSize, file.size);
                    fileReader.readAsArrayBuffer(file.slice(start, end));
                }

                loadNext();
            });
        },
        async checkFile(fileItem) {
            try {
                const response = await axios.post(`${this.apiBaseUrl}/check`, {
                    fileHash: fileItem.hash,
                    fileName: fileItem.name,
                    fileSize: fileItem.size,
                    storageType: this.storageType
                });
                return response.data.data;
            } catch (error) {
                console.error('检查文件失败:', error);
                throw new Error('检查文件失败');
            }
        },
        async uploadChunks(fileItem, uploadedChunks) {
            const totalChunks = fileItem.totalChunks;
            const chunksToUpload = [];

            // 找出需要上传的分片
            for (let i = 0; i < totalChunks; i++) {
                if (!uploadedChunks.includes(i)) {
                    chunksToUpload.push(i);
                }
            }

            // 并发上传分片（限制并发数为3）
            const concurrency = 3;
            for (let i = 0; i < chunksToUpload.length; i += concurrency) {
                const batch = chunksToUpload.slice(i, i + concurrency);
                await Promise.all(batch.map(chunkIndex => this.uploadChunk(fileItem, chunkIndex)));
            }
        },
        async uploadChunk(fileItem, chunkIndex) {
            const start = chunkIndex * this.chunkSize;
            const end = Math.min(start + this.chunkSize, fileItem.size);
            const chunk = fileItem.file.slice(start, end);

            const formData = new FormData();
            formData.append('fileHash', fileItem.hash);
            formData.append('fileName', fileItem.name);
            formData.append('fileSize', fileItem.size);
            formData.append('chunkIndex', chunkIndex);
            formData.append('chunkSize', chunk.size);
            formData.append('totalChunks', fileItem.totalChunks);
            formData.append('storageType', this.storageType);
            formData.append('chunk', chunk, `${fileItem.name}.part${chunkIndex}`);

            try {
                await axios.post(`${this.apiBaseUrl}/chunk`, formData, {
                    headers: {
                        'Content-Type': 'multipart/form-data'
                    }
                });

                fileItem.uploadedChunks++;
                fileItem.progress = Math.round((fileItem.uploadedChunks / fileItem.totalChunks) * 100);
            } catch (error) {
                console.error(`分片 ${chunkIndex} 上传失败:`, error);
                throw error;
            }
        },
        async mergeFile(fileItem) {
            try {
                const response = await axios.post(`${this.apiBaseUrl}/merge`, {
                    fileHash: fileItem.hash,
                    fileName: fileItem.name,
                    fileSize: fileItem.size,
                    totalChunks: fileItem.totalChunks,
                    storageType: this.storageType
                });
                return response.data.data;
            } catch (error) {
                console.error('合并文件失败:', error);
                throw new Error('合并文件失败');
            }
        },
        formatFileSize(size) {
            if (size < 1024) {
                return size + ' B';
            } else if (size < 1024 * 1024) {
                return (size / 1024).toFixed(2) + ' KB';
            } else if (size < 1024 * 1024 * 1024) {
                return (size / (1024 * 1024)).toFixed(2) + ' MB';
            } else {
                return (size / (1024 * 1024 * 1024)).toFixed(2) + ' GB';
            }
        },
        getStatusText(status) {
            const statusMap = {
                'waiting': '等待上传',
                'uploading': '上传中',
                'success': '上传成功',
                'error': '上传失败'
            };
            return statusMap[status] || status;
        }
    }
}).mount('#app');

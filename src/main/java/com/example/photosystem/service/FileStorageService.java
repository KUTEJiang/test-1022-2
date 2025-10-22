package com.example.photosystem.service;

import com.example.photosystem.config.FileProperties;
import com.example.photosystem.exception.FileNotFoundException;
import com.example.photosystem.exception.FileStorageException;
import org.apache.commons.io.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

/**
 * Service for file storage operations
 */
@Service
public class FileStorageService {
    
    private static final Logger logger = LoggerFactory.getLogger(FileStorageService.class);
    
    private final FileProperties fileProperties;
    private final Path uploadPath;
    private final Path tempPath;
    private final Path thumbnailPath;
    
    public FileStorageService(FileProperties fileProperties) {
        this.fileProperties = fileProperties;
        this.uploadPath = Paths.get(fileProperties.getUpload().getPath()).toAbsolutePath().normalize();
        this.tempPath = Paths.get(fileProperties.getUpload().getTempPath()).toAbsolutePath().normalize();
        this.thumbnailPath = this.uploadPath.resolve("thumbnails");
        
        // Create directories if they don't exist
        createDirectories();
    }
    
    /**
     * Store uploaded file
     */
    public StorageResult storeFile(MultipartFile file, String category) {
        try {
            String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
            if (originalFilename.contains("..")) {
                throw new FileStorageException("Invalid file path: " + originalFilename);
            }
            
            // Generate unique filename
            String fileExtension = getFileExtension(originalFilename);
            String uniqueFilename = generateUniqueFilename(fileExtension);
            
            // Create category subdirectory
            Path categoryPath = createCategoryPath(category);
            Path targetLocation = categoryPath.resolve(uniqueFilename);
            
            // Copy file to target location
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
            
            // Calculate file checksum
            String checksum = calculateChecksum(targetLocation);
            
            // Create storage result
            StorageResult result = new StorageResult();
            result.setFileId(UUID.randomUUID().toString());
            result.setOriginalName(originalFilename);
            result.setStoredName(uniqueFilename);
            result.setFilePath(targetLocation.toString());
            result.setFileSize(file.getSize());
            result.setChecksum(checksum);
            result.setCategory(category != null ? category : "default");
            
            logger.info("File stored successfully: {} -> {}", originalFilename, uniqueFilename);
            return result;
            
        } catch (IOException e) {
            logger.error("Failed to store file: {}", file.getOriginalFilename(), e);
            throw new FileStorageException("Failed to store file: " + file.getOriginalFilename(), e);
        }
    }
    
    /**
     * Load file as Resource
     */
    public Path loadFile(String filename) {
        try {
            Path filePath = uploadPath.resolve(filename).normalize();
            if (!filePath.startsWith(uploadPath)) {
                throw new FileStorageException("Invalid file path: " + filename);
            }
            
            if (!Files.exists(filePath)) {
                throw new FileNotFoundException("File not found: " + filename);
            }
            
            return filePath;
            
        } catch (Exception e) {
            logger.error("Failed to load file: {}", filename, e);
            throw new FileStorageException("Failed to load file: " + filename, e);
        }
    }
    
    /**
     * Load file by full path
     */
    public Path loadFileByPath(String filePath) {
        try {
            Path path = Paths.get(filePath).normalize();
            
            if (!Files.exists(path)) {
                throw new FileNotFoundException("File not found: " + filePath);
            }
            
            return path;
            
        } catch (Exception e) {
            logger.error("Failed to load file by path: {}", filePath, e);
            throw new FileStorageException("Failed to load file: " + filePath, e);
        }
    }
    
    /**
     * Delete file
     */
    public boolean deleteFile(String filePath) {
        try {
            Path path = Paths.get(filePath);
            boolean deleted = Files.deleteIfExists(path);
            
            if (deleted) {
                logger.info("File deleted successfully: {}", filePath);
            } else {
                logger.warn("File not found for deletion: {}", filePath);
            }
            
            return deleted;
            
        } catch (IOException e) {
            logger.error("Failed to delete file: {}", filePath, e);
            throw new FileStorageException("Failed to delete file: " + filePath, e);
        }
    }
    
    /**
     * Store thumbnail
     */
    public String storeThumbnail(byte[] thumbnailData, String originalFilename) {
        try {
            String fileExtension = getFileExtension(originalFilename);
            String thumbnailFilename = "thumb_" + generateUniqueFilename(fileExtension);
            Path thumbnailFile = thumbnailPath.resolve(thumbnailFilename);
            
            Files.write(thumbnailFile, thumbnailData);
            
            logger.debug("Thumbnail stored: {}", thumbnailFilename);
            return thumbnailFile.toString();
            
        } catch (IOException e) {
            logger.error("Failed to store thumbnail for: {}", originalFilename, e);
            throw new FileStorageException("Failed to store thumbnail", e);
        }
    }
    
    /**
     * Check if file exists
     */
    public boolean fileExists(String filePath) {
        return Files.exists(Paths.get(filePath));
    }
    
    /**
     * Get file size
     */
    public long getFileSize(String filePath) {
        try {
            return Files.size(Paths.get(filePath));
        } catch (IOException e) {
            logger.error("Failed to get file size: {}", filePath, e);
            return 0;
        }
    }
    
    /**
     * Create temporary file
     */
    public Path createTempFile(String prefix, String suffix) {
        try {
            return Files.createTempFile(tempPath, prefix, suffix);
        } catch (IOException e) {
            logger.error("Failed to create temporary file", e);
            throw new FileStorageException("Failed to create temporary file", e);
        }
    }
    
    /**
     * Copy file to another location
     */
    public void copyFile(Path source, Path target) {
        try {
            Files.createDirectories(target.getParent());
            Files.copy(source, target, StandardCopyOption.REPLACE_EXISTING);
            logger.debug("File copied from {} to {}", source, target);
        } catch (IOException e) {
            logger.error("Failed to copy file from {} to {}", source, target, e);
            throw new FileStorageException("Failed to copy file", e);
        }
    }
    
    /**
     * Get file input stream
     */
    public InputStream getFileInputStream(String filePath) {
        try {
            Path path = Paths.get(filePath);
            return Files.newInputStream(path);
        } catch (IOException e) {
            logger.error("Failed to get input stream for file: {}", filePath, e);
            throw new FileStorageException("Failed to read file: " + filePath, e);
        }
    }
    
    /**
     * Calculate storage statistics
     */
    public StorageStats getStorageStats() {
        try {
            StorageStats stats = new StorageStats();
            stats.setTotalFiles(countFilesRecursively(uploadPath));
            stats.setTotalSize(calculateDirectorySize(uploadPath));
            stats.setAvailableSpace(Files.getFileStore(uploadPath).getUsableSpace());
            
            return stats;
            
        } catch (IOException e) {
            logger.error("Failed to calculate storage statistics", e);
            throw new FileStorageException("Failed to get storage statistics", e);
        }
    }
    
    // Private helper methods
    
    private void createDirectories() {
        try {
            Files.createDirectories(uploadPath);
            Files.createDirectories(tempPath);
            Files.createDirectories(thumbnailPath);
            logger.info("Storage directories initialized: {}", uploadPath);
        } catch (IOException e) {
            logger.error("Failed to create storage directories", e);
            throw new FileStorageException("Failed to initialize storage directories", e);
        }
    }
    
    private Path createCategoryPath(String category) {
        try {
            String categoryName = (category != null && !category.trim().isEmpty()) ? category : "default";
            
            // Create date-based subdirectory structure
            LocalDateTime now = LocalDateTime.now();
            String yearMonth = now.format(DateTimeFormatter.ofPattern("yyyy/MM"));
            
            Path categoryPath = uploadPath.resolve(categoryName).resolve(yearMonth);
            Files.createDirectories(categoryPath);
            
            return categoryPath;
        } catch (IOException e) {
            logger.error("Failed to create category path for: {}", category, e);
            throw new FileStorageException("Failed to create category directory", e);
        }
    }
    
    private String generateUniqueFilename(String extension) {
        String timestamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss"));
        String uuid = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        return String.format("%s_%s.%s", timestamp, uuid, extension);
    }
    
    private String getFileExtension(String filename) {
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDotIndex + 1).toLowerCase();
    }
    
    private String calculateChecksum(Path filePath) {
        try {
            MessageDigest md5 = MessageDigest.getInstance("MD5");
            try (InputStream is = Files.newInputStream(filePath);
                 DigestInputStream dis = new DigestInputStream(is, md5)) {
                
                byte[] buffer = new byte[8192];
                while (dis.read(buffer) != -1) {
                    // Reading file to calculate digest
                }
            }
            
            byte[] digest = md5.digest();
            StringBuilder sb = new StringBuilder();
            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
            
        } catch (NoSuchAlgorithmException | IOException e) {
            logger.error("Failed to calculate checksum for: {}", filePath, e);
            throw new FileStorageException("Failed to calculate file checksum", e);
        }
    }
    
    private long countFilesRecursively(Path directory) {
        try {
            return Files.walk(directory)
                    .filter(Files::isRegularFile)
                    .count();
        } catch (IOException e) {
            logger.error("Failed to count files in: {}", directory, e);
            return 0;
        }
    }
    
    private long calculateDirectorySize(Path directory) {
        try {
            return Files.walk(directory)
                    .filter(Files::isRegularFile)
                    .mapToLong(path -> {
                        try {
                            return Files.size(path);
                        } catch (IOException e) {
                            return 0;
                        }
                    })
                    .sum();
        } catch (IOException e) {
            logger.error("Failed to calculate directory size: {}", directory, e);
            return 0;
        }
    }
    
    // Inner classes for data transfer
    
    public static class StorageResult {
        private String fileId;
        private String originalName;
        private String storedName;
        private String filePath;
        private Long fileSize;
        private String checksum;
        private String category;
        
        // Getters and Setters
        public String getFileId() { return fileId; }
        public void setFileId(String fileId) { this.fileId = fileId; }
        
        public String getOriginalName() { return originalName; }
        public void setOriginalName(String originalName) { this.originalName = originalName; }
        
        public String getStoredName() { return storedName; }
        public void setStoredName(String storedName) { this.storedName = storedName; }
        
        public String getFilePath() { return filePath; }
        public void setFilePath(String filePath) { this.filePath = filePath; }
        
        public Long getFileSize() { return fileSize; }
        public void setFileSize(Long fileSize) { this.fileSize = fileSize; }
        
        public String getChecksum() { return checksum; }
        public void setChecksum(String checksum) { this.checksum = checksum; }
        
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
    }
    
    public static class StorageStats {
        private long totalFiles;
        private long totalSize;
        private long availableSpace;
        
        // Getters and Setters
        public long getTotalFiles() { return totalFiles; }
        public void setTotalFiles(long totalFiles) { this.totalFiles = totalFiles; }
        
        public long getTotalSize() { return totalSize; }
        public void setTotalSize(long totalSize) { this.totalSize = totalSize; }
        
        public long getAvailableSpace() { return availableSpace; }
        public void setAvailableSpace(long availableSpace) { this.availableSpace = availableSpace; }
    }
}
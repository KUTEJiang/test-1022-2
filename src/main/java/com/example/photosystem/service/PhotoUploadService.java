package com.example.photosystem.service;

import com.example.photosystem.dto.PhotoUploadResponse;
import com.example.photosystem.entity.FileAccessRecord;
import com.example.photosystem.entity.PhotoMetadata;
import com.example.photosystem.exception.DuplicateFileException;
import com.example.photosystem.exception.FileStorageException;
import com.example.photosystem.repository.FileAccessRecordRepository;
import com.example.photosystem.repository.PhotoMetadataRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.awt.*;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Service for photo upload operations
 */
@Service
@Transactional
public class PhotoUploadService {
    
    private static final Logger logger = LoggerFactory.getLogger(PhotoUploadService.class);
    
    private final PhotoValidationService validationService;
    private final FileStorageService storageService;
    private final PhotoProcessingService processingService;
    private final PhotoMetadataRepository metadataRepository;
    private final FileAccessRecordRepository accessRecordRepository;
    
    public PhotoUploadService(PhotoValidationService validationService,
                             FileStorageService storageService,
                             PhotoProcessingService processingService,
                             PhotoMetadataRepository metadataRepository,
                             FileAccessRecordRepository accessRecordRepository) {
        this.validationService = validationService;
        this.storageService = storageService;
        this.processingService = processingService;
        this.metadataRepository = metadataRepository;
        this.accessRecordRepository = accessRecordRepository;
    }
    
    /**
     * Upload single photo
     */
    public PhotoUploadResponse uploadPhoto(MultipartFile file, String category, String uploaderId, String clientIp) {
        logger.info("Starting photo upload process for file: {}", file.getOriginalFilename());
        
        try {
            // Step 1: Validate file
            validationService.validateFile(file);
            
            // Step 2: Check for duplicates
            String detectedMimeType = validationService.detectMimeType(file);
            
            // Step 3: Store file
            FileStorageService.StorageResult storageResult = storageService.storeFile(file, category);
            
            // Step 4: Check for duplicate by checksum
            Optional<PhotoMetadata> existingPhoto = metadataRepository.findByChecksumAndIsActiveTrue(storageResult.getChecksum());
            if (existingPhoto.isPresent()) {
                // Delete the newly stored file since it's a duplicate
                storageService.deleteFile(storageResult.getFilePath());
                
                logger.warn("Duplicate file detected: {} (checksum: {})", file.getOriginalFilename(), storageResult.getChecksum());
                throw new DuplicateFileException("File already exists: " + existingPhoto.get().getOriginalName());
            }
            
            // Step 5: Create metadata entity
            PhotoMetadata metadata = createPhotoMetadata(storageResult, detectedMimeType, uploaderId);
            
            // Step 6: Get image dimensions
            Path imagePath = storageService.loadFileByPath(storageResult.getFilePath());
            Dimension dimensions = processingService.getImageDimensions(imagePath);
            metadata.setImageWidth(dimensions.width);
            metadata.setImageHeight(dimensions.height);
            
            // Step 7: Save metadata
            metadata = metadataRepository.save(metadata);
            
            // Step 8: Process image asynchronously (generate thumbnail)
            processImageAsync(imagePath, metadata.getFileId(), file.getOriginalFilename());
            
            // Step 9: Record upload activity
            recordUploadActivity(metadata.getFileId(), uploaderId, clientIp);
            
            // Step 10: Create response
            PhotoUploadResponse response = createUploadResponse(metadata);
            
            logger.info("Photo upload completed successfully: {} -> {}", 
                    file.getOriginalFilename(), metadata.getStoredName());
                    
            return response;
            
        } catch (Exception e) {
            logger.error("Failed to upload photo: {}", file.getOriginalFilename(), e);
            throw e;
        }
    }
    
    /**
     * Upload multiple photos
     */
    public List<PhotoUploadResponse> uploadPhotos(MultipartFile[] files, String category, String uploaderId, String clientIp) {
        logger.info("Starting batch photo upload for {} files", files.length);
        
        List<PhotoUploadResponse> responses = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        
        for (MultipartFile file : files) {
            try {
                PhotoUploadResponse response = uploadPhoto(file, category, uploaderId, clientIp);
                responses.add(response);
            } catch (Exception e) {
                String error = String.format("Failed to upload %s: %s", file.getOriginalFilename(), e.getMessage());
                errors.add(error);
                logger.error("Error in batch upload for file: {}", file.getOriginalFilename(), e);
            }
        }
        
        if (!errors.isEmpty()) {
            logger.warn("Batch upload completed with errors: {}", errors);
            // You might want to include error information in the response
        }
        
        logger.info("Batch photo upload completed: {} successful, {} failed", responses.size(), errors.size());
        return responses;
    }
    
    /**
     * Process image asynchronously
     */
    @Async("fileProcessingExecutor")
    public void processImageAsync(Path imagePath, String fileId, String originalName) {
        try {
            logger.debug("Starting async image processing for: {}", originalName);
            
            // Generate thumbnail
            CompletableFuture<byte[]> thumbnailFuture = processingService.generateThumbnail(imagePath, originalName);
            
            thumbnailFuture.thenAccept(thumbnailData -> {
                try {
                    // Store thumbnail
                    String thumbnailPath = storageService.storeThumbnail(thumbnailData, originalName);
                    
                    // Update metadata with thumbnail path
                    Optional<PhotoMetadata> photoOpt = metadataRepository.findById(fileId);
                    if (photoOpt.isPresent()) {
                        PhotoMetadata photo = photoOpt.get();
                        photo.setThumbnailPath(thumbnailPath);
                        metadataRepository.save(photo);
                        
                        logger.debug("Thumbnail processing completed for: {}", originalName);
                    }
                } catch (Exception e) {
                    logger.error("Failed to store thumbnail for: {}", originalName, e);
                }
            }).exceptionally(throwable -> {
                logger.error("Failed to generate thumbnail for: {}", originalName, throwable);
                return null;
            });
            
        } catch (Exception e) {
            logger.error("Error in async image processing for: {}", originalName, e);
        }
    }
    
    /**
     * Replace existing photo
     */
    public PhotoUploadResponse replacePhoto(String fileId, MultipartFile newFile, String uploaderId, String clientIp) {
        logger.info("Replacing photo with ID: {}", fileId);
        
        Optional<PhotoMetadata> existingPhotoOpt = metadataRepository.findById(fileId);
        if (existingPhotoOpt.isEmpty()) {
            throw new FileStorageException("Photo not found with ID: " + fileId);
        }
        
        PhotoMetadata existingPhoto = existingPhotoOpt.get();
        
        // Delete old file
        storageService.deleteFile(existingPhoto.getFilePath());
        if (existingPhoto.getThumbnailPath() != null) {
            storageService.deleteFile(existingPhoto.getThumbnailPath());
        }
        
        // Upload new file
        PhotoUploadResponse response = uploadPhoto(newFile, existingPhoto.getCategory(), uploaderId, clientIp);
        
        // Mark old metadata as inactive
        existingPhoto.setIsActive(false);
        metadataRepository.save(existingPhoto);
        
        logger.info("Photo replacement completed: {} -> {}", existingPhoto.getOriginalName(), newFile.getOriginalFilename());
        return response;
    }
    
    /**
     * Get upload progress (placeholder for future implementation)
     */
    public UploadProgress getUploadProgress(String sessionId) {
        // This would typically involve tracking upload progress
        // For now, return a simple response
        return new UploadProgress(sessionId, 100, "COMPLETED");
    }
    
    // Private helper methods
    
    private PhotoMetadata createPhotoMetadata(FileStorageService.StorageResult storageResult, 
                                            String mimeType, String uploaderId) {
        PhotoMetadata metadata = new PhotoMetadata(
                storageResult.getFileId(),
                storageResult.getOriginalName(),
                storageResult.getStoredName(),
                storageResult.getFilePath(),
                storageResult.getFileSize(),
                mimeType,
                getFileExtension(storageResult.getOriginalName()),
                storageResult.getChecksum()
        );
        
        metadata.setCategory(storageResult.getCategory());
        metadata.setUploaderId(uploaderId);
        metadata.setUploadTime(LocalDateTime.now());
        
        return metadata;
    }
    
    private PhotoUploadResponse createUploadResponse(PhotoMetadata metadata) {
        PhotoUploadResponse response = new PhotoUploadResponse(
                metadata.getFileId(),
                metadata.getStoredName(),
                metadata.getOriginalName(),
                metadata.getFileSize(),
                metadata.getUploadTime()
        );
        
        response.setCategory(metadata.getCategory());
        response.setMimeType(metadata.getMimeType());
        response.setImageWidth(metadata.getImageWidth());
        response.setImageHeight(metadata.getImageHeight());
        response.setChecksum(metadata.getChecksum());
        
        // Set URLs
        response.setDownloadUrl("/api/photos/" + metadata.getFileId());
        response.setPreviewUrl("/api/photos/preview/" + metadata.getFileId());
        
        return response;
    }
    
    private void recordUploadActivity(String fileId, String uploaderId, String clientIp) {
        try {
            FileAccessRecord record = new FileAccessRecord(fileId, FileAccessRecord.OperationType.UPLOAD, clientIp);
            record.setUserId(uploaderId);
            record.setAccessTime(LocalDateTime.now());
            record.setStatusCode(200);
            
            accessRecordRepository.save(record);
            
        } catch (Exception e) {
            logger.error("Failed to record upload activity for file: {}", fileId, e);
            // Don't throw exception as this is not critical for upload success
        }
    }
    
    private String getFileExtension(String filename) {
        int lastDotIndex = filename.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == filename.length() - 1) {
            return "";
        }
        return filename.substring(lastDotIndex + 1).toLowerCase();
    }
    
    // Inner classes
    
    public static class UploadProgress {
        private String sessionId;
        private int progressPercent;
        private String status;
        private String message;
        
        public UploadProgress(String sessionId, int progressPercent, String status) {
            this.sessionId = sessionId;
            this.progressPercent = progressPercent;
            this.status = status;
        }
        
        // Getters and Setters
        public String getSessionId() { return sessionId; }
        public void setSessionId(String sessionId) { this.sessionId = sessionId; }
        
        public int getProgressPercent() { return progressPercent; }
        public void setProgressPercent(int progressPercent) { this.progressPercent = progressPercent; }
        
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
        
        public String getMessage() { return message; }
        public void setMessage(String message) { this.message = message; }
    }
}
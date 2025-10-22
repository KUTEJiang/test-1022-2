package com.example.photosystem.controller;

import com.example.photosystem.dto.ApiResponse;
import com.example.photosystem.dto.PagedResponse;
import com.example.photosystem.entity.PhotoMetadata;
import com.example.photosystem.repository.PhotoMetadataRepository;
import com.example.photosystem.service.FileStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Optional;

/**
 * Controller for photo management operations
 */
@RestController
@RequestMapping("/api/photos")
@CrossOrigin(origins = "*", maxAge = 3600)
public class PhotoManagementController {
    
    private static final Logger logger = LoggerFactory.getLogger(PhotoManagementController.class);
    
    private final PhotoMetadataRepository metadataRepository;
    private final FileStorageService storageService;
    
    public PhotoManagementController(PhotoMetadataRepository metadataRepository,
                                   FileStorageService storageService) {
        this.metadataRepository = metadataRepository;
        this.storageService = storageService;
    }
    
    /**
     * Get all photos with pagination
     */
    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<PhotoMetadata>>> getAllPhotos(
            @PageableDefault(size = 20) Pageable pageable,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String keyword) {
        
        logger.debug("Getting photos list - page: {}, size: {}, category: {}, keyword: {}", 
                pageable.getPageNumber(), pageable.getPageSize(), category, keyword);
        
        try {
            Page<PhotoMetadata> photoPage;
            
            if (keyword != null && !keyword.trim().isEmpty()) {
                photoPage = metadataRepository.findByOriginalNameContainingIgnoreCase(keyword.trim(), pageable);
            } else if (category != null && !category.trim().isEmpty()) {
                photoPage = metadataRepository.findByIsActiveTrueAndCategory(category.trim(), pageable);
            } else {
                photoPage = metadataRepository.findByIsActiveTrue(pageable);
            }
            
            PagedResponse<PhotoMetadata> response = new PagedResponse<>(photoPage);
            
            return ResponseEntity.ok(ApiResponse.success("Photos retrieved successfully", response));
            
        } catch (Exception e) {
            logger.error("Error retrieving photos", e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Failed to retrieve photos: " + e.getMessage()));
        }
    }
    
    /**
     * Get photo by ID
     */
    @GetMapping("/{fileId}/metadata")
    public ResponseEntity<ApiResponse<PhotoMetadata>> getPhotoById(@PathVariable String fileId) {
        logger.debug("Getting photo metadata for ID: {}", fileId);
        
        try {
            Optional<PhotoMetadata> photoOpt = metadataRepository.findById(fileId);
            
            if (photoOpt.isEmpty() || !photoOpt.get().getIsActive()) {
                return ResponseEntity.notFound().build();
            }
            
            return ResponseEntity.ok(ApiResponse.success("Photo metadata retrieved successfully", photoOpt.get()));
            
        } catch (Exception e) {
            logger.error("Error getting photo by ID: {}", fileId, e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Failed to get photo: " + e.getMessage()));
        }
    }
    
    /**
     * Delete photo
     */
    @DeleteMapping("/{fileId}")
    public ResponseEntity<ApiResponse<Void>> deletePhoto(@PathVariable String fileId) {
        logger.info("Deleting photo with ID: {}", fileId);
        
        try {
            Optional<PhotoMetadata> photoOpt = metadataRepository.findById(fileId);
            
            if (photoOpt.isEmpty() || !photoOpt.get().getIsActive()) {
                return ResponseEntity.notFound().build();
            }
            
            PhotoMetadata photo = photoOpt.get();
            
            // Mark as inactive instead of physical deletion
            photo.setIsActive(false);
            metadataRepository.save(photo);
            
            // Optionally, delete physical files
            try {
                storageService.deleteFile(photo.getFilePath());
                if (photo.getThumbnailPath() != null) {
                    storageService.deleteFile(photo.getThumbnailPath());
                }
            } catch (Exception e) {
                logger.warn("Failed to delete physical files for photo: {}", fileId, e);
                // Continue with logical deletion even if physical deletion fails
            }
            
            logger.info("Photo deleted successfully: {}", fileId);
            return ResponseEntity.ok(ApiResponse.success("Photo deleted successfully"));
            
        } catch (Exception e) {
            logger.error("Error deleting photo: {}", fileId, e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Failed to delete photo: " + e.getMessage()));
        }
    }
    
    /**
     * Update photo metadata
     */
    @PutMapping("/{fileId}/metadata")
    public ResponseEntity<ApiResponse<PhotoMetadata>> updatePhotoMetadata(
            @PathVariable String fileId,
            @RequestBody PhotoMetadataUpdateRequest request) {
        
        logger.info("Updating metadata for photo ID: {}", fileId);
        
        try {
            Optional<PhotoMetadata> photoOpt = metadataRepository.findById(fileId);
            
            if (photoOpt.isEmpty() || !photoOpt.get().getIsActive()) {
                return ResponseEntity.notFound().build();
            }
            
            PhotoMetadata photo = photoOpt.get();
            
            // Update allowed fields
            if (request.getDescription() != null) {
                photo.setDescription(request.getDescription());
            }
            if (request.getCategory() != null) {
                photo.setCategory(request.getCategory());
            }
            
            photo = metadataRepository.save(photo);
            
            return ResponseEntity.ok(ApiResponse.success("Photo metadata updated successfully", photo));
            
        } catch (Exception e) {
            logger.error("Error updating photo metadata: {}", fileId, e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Failed to update photo metadata: " + e.getMessage()));
        }
    }
    
    /**
     * Get storage statistics
     */
    @GetMapping("/statistics")
    public ResponseEntity<ApiResponse<StorageStatistics>> getStorageStatistics() {
        logger.info("Getting storage statistics");
        
        try {
            FileStorageService.StorageStats storageStats = storageService.getStorageStats();
            long totalPhotos = metadataRepository.countByIsActiveTrueAndCategory("default") +
                             metadataRepository.countByIsActiveTrueAndCategory("gallery") +
                             metadataRepository.countByIsActiveTrueAndCategory("profile");
            
            StorageStatistics stats = new StorageStatistics();
            stats.setTotalFiles(storageStats.getTotalFiles());
            stats.setTotalSize(storageStats.getTotalSize());
            stats.setAvailableSpace(storageStats.getAvailableSpace());
            stats.setTotalPhotos(totalPhotos);
            
            return ResponseEntity.ok(ApiResponse.success("Storage statistics retrieved successfully", stats));
            
        } catch (Exception e) {
            logger.error("Error getting storage statistics", e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Failed to get storage statistics: " + e.getMessage()));
        }
    }
    
    // Inner classes for request/response DTOs
    
    public static class PhotoMetadataUpdateRequest {
        private String description;
        private String category;
        
        // Getters and Setters
        public String getDescription() { return description; }
        public void setDescription(String description) { this.description = description; }
        
        public String getCategory() { return category; }
        public void setCategory(String category) { this.category = category; }
    }
    
    public static class StorageStatistics {
        private long totalFiles;
        private long totalSize;
        private long availableSpace;
        private long totalPhotos;
        
        // Getters and Setters
        public long getTotalFiles() { return totalFiles; }
        public void setTotalFiles(long totalFiles) { this.totalFiles = totalFiles; }
        
        public long getTotalSize() { return totalSize; }
        public void setTotalSize(long totalSize) { this.totalSize = totalSize; }
        
        public long getAvailableSpace() { return availableSpace; }
        public void setAvailableSpace(long availableSpace) { this.availableSpace = availableSpace; }
        
        public long getTotalPhotos() { return totalPhotos; }
        public void setTotalPhotos(long totalPhotos) { this.totalPhotos = totalPhotos; }
    }
}
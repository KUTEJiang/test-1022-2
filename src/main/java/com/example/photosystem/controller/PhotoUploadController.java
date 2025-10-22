package com.example.photosystem.controller;

import com.example.photosystem.dto.ApiResponse;
import com.example.photosystem.dto.PhotoUploadResponse;
import com.example.photosystem.service.PhotoUploadService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;

/**
 * Controller for photo upload operations
 */
@RestController
@RequestMapping("/api/photos")
@CrossOrigin(origins = "*", maxAge = 3600)
public class PhotoUploadController {
    
    private static final Logger logger = LoggerFactory.getLogger(PhotoUploadController.class);
    
    private final PhotoUploadService uploadService;
    
    public PhotoUploadController(PhotoUploadService uploadService) {
        this.uploadService = uploadService;
    }
    
    /**
     * Upload single photo
     */
    @PostMapping("/upload")
    public ResponseEntity<ApiResponse<PhotoUploadResponse>> uploadPhoto(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "category", required = false) String category,
            HttpServletRequest request) {
        
        logger.info("Received photo upload request for file: {}", file.getOriginalFilename());
        
        try {
            String clientIp = getClientIpAddress(request);
            String uploaderId = getCurrentUserId(request); // In real app, get from security context
            
            PhotoUploadResponse response = uploadService.uploadPhoto(file, category, uploaderId, clientIp);
            
            return ResponseEntity.ok(ApiResponse.success("Photo uploaded successfully", response));
            
        } catch (Exception e) {
            logger.error("Error uploading photo: {}", file.getOriginalFilename(), e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Failed to upload photo: " + e.getMessage()));
        }
    }
    
    /**
     * Upload multiple photos
     */
    @PostMapping("/batch-upload")
    public ResponseEntity<ApiResponse<List<PhotoUploadResponse>>> uploadPhotos(
            @RequestParam("files") MultipartFile[] files,
            @RequestParam(value = "category", required = false) String category,
            HttpServletRequest request) {
        
        logger.info("Received batch photo upload request for {} files", files.length);
        
        try {
            String clientIp = getClientIpAddress(request);
            String uploaderId = getCurrentUserId(request);
            
            List<PhotoUploadResponse> responses = uploadService.uploadPhotos(files, category, uploaderId, clientIp);
            
            return ResponseEntity.ok(ApiResponse.success(
                    String.format("Batch upload completed: %d files processed", responses.size()), 
                    responses));
            
        } catch (Exception e) {
            logger.error("Error in batch photo upload", e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Batch upload failed: " + e.getMessage()));
        }
    }
    
    /**
     * Replace existing photo
     */
    @PutMapping("/{fileId}/replace")
    public ResponseEntity<ApiResponse<PhotoUploadResponse>> replacePhoto(
            @PathVariable String fileId,
            @RequestParam("file") MultipartFile file,
            HttpServletRequest request) {
        
        logger.info("Received photo replacement request for file ID: {}", fileId);
        
        try {
            String clientIp = getClientIpAddress(request);
            String uploaderId = getCurrentUserId(request);
            
            PhotoUploadResponse response = uploadService.replacePhoto(fileId, file, uploaderId, clientIp);
            
            return ResponseEntity.ok(ApiResponse.success("Photo replaced successfully", response));
            
        } catch (Exception e) {
            logger.error("Error replacing photo: {}", fileId, e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Failed to replace photo: " + e.getMessage()));
        }
    }
    
    /**
     * Get upload progress
     */
    @GetMapping("/upload-progress/{sessionId}")
    public ResponseEntity<ApiResponse<PhotoUploadService.UploadProgress>> getUploadProgress(
            @PathVariable String sessionId) {
        
        try {
            PhotoUploadService.UploadProgress progress = uploadService.getUploadProgress(sessionId);
            return ResponseEntity.ok(ApiResponse.success(progress));
            
        } catch (Exception e) {
            logger.error("Error getting upload progress for session: {}", sessionId, e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Failed to get upload progress: " + e.getMessage()));
        }
    }
    
    // Private helper methods
    
    private String getClientIpAddress(HttpServletRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        
        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isEmpty()) {
            return xRealIp;
        }
        
        return request.getRemoteAddr();
    }
    
    private String getCurrentUserId(HttpServletRequest request) {
        // In a real application, this would extract user ID from security context
        // For demo purposes, return a default value
        return "user123";
    }
}
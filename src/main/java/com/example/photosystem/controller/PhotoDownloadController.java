package com.example.photosystem.controller;

import com.example.photosystem.dto.ApiResponse;
import com.example.photosystem.entity.PhotoMetadata;
import com.example.photosystem.service.PhotoDownloadService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Controller for photo download operations
 */
@RestController
@RequestMapping("/api/photos")
@CrossOrigin(origins = "*", maxAge = 3600)
public class PhotoDownloadController {
    
    private static final Logger logger = LoggerFactory.getLogger(PhotoDownloadController.class);
    
    private final PhotoDownloadService downloadService;
    
    public PhotoDownloadController(PhotoDownloadService downloadService) {
        this.downloadService = downloadService;
    }
    
    /**
     * Download photo by ID
     */
    @GetMapping("/{fileId}")
    public ResponseEntity<Resource> downloadPhoto(@PathVariable String fileId, HttpServletRequest request) {
        logger.info("Download request for photo ID: {}", fileId);
        
        try {
            return downloadService.downloadFile(fileId, request);
        } catch (Exception e) {
            logger.error("Error downloading photo: {}", fileId, e);
            throw e;
        }
    }
    
    /**
     * Preview photo (thumbnail or compressed version)
     */
    @GetMapping("/preview/{fileId}")
    public ResponseEntity<Resource> previewPhoto(@PathVariable String fileId, HttpServletRequest request) {
        logger.info("Preview request for photo ID: {}", fileId);
        
        try {
            return downloadService.previewFile(fileId, request);
        } catch (Exception e) {
            logger.error("Error generating preview for photo: {}", fileId, e);
            throw e;
        }
    }
    
    /**
     * Get photo information/metadata
     */
    @GetMapping("/{fileId}/info")
    public ResponseEntity<ApiResponse<PhotoMetadata>> getPhotoInfo(@PathVariable String fileId, HttpServletRequest request) {
        logger.info("Info request for photo ID: {}", fileId);
        
        try {
            PhotoMetadata photoInfo = downloadService.getFileInfo(fileId, request);
            return ResponseEntity.ok(ApiResponse.success("Photo information retrieved successfully", photoInfo));
        } catch (Exception e) {
            logger.error("Error getting photo info: {}", fileId, e);
            return ResponseEntity.badRequest()
                    .body(ApiResponse.error("Failed to get photo information: " + e.getMessage()));
        }
    }
    
    /**
     * Stream photo content directly
     */
    @GetMapping("/{fileId}/stream")
    public void streamPhoto(@PathVariable String fileId, 
                           HttpServletRequest request, 
                           HttpServletResponse response) throws IOException {
        logger.info("Stream request for photo ID: {}", fileId);
        
        try {
            downloadService.streamFile(fileId, response.getOutputStream(), request);
        } catch (Exception e) {
            logger.error("Error streaming photo: {}", fileId, e);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, "Error streaming file");
        }
    }
}
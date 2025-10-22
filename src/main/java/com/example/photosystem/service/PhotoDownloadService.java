package com.example.photosystem.service;

import com.example.photosystem.config.FileProperties;
import com.example.photosystem.entity.FileAccessRecord;
import com.example.photosystem.entity.PhotoMetadata;
import com.example.photosystem.exception.AccessDeniedException;
import com.example.photosystem.exception.FileNotFoundException;
import com.example.photosystem.repository.FileAccessRecordRepository;
import com.example.photosystem.repository.PhotoMetadataRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.InputStreamResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRange;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.servlet.http.HttpServletRequest;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Service for photo download operations
 */
@Service
@Transactional
public class PhotoDownloadService {
    
    private static final Logger logger = LoggerFactory.getLogger(PhotoDownloadService.class);
    private static final Logger accessLogger = LoggerFactory.getLogger("ACCESS_LOG");
    
    private final FileStorageService storageService;
    private final PhotoMetadataRepository metadataRepository;
    private final FileAccessRecordRepository accessRecordRepository;
    private final FileProperties fileProperties;
    
    public PhotoDownloadService(FileStorageService storageService,
                               PhotoMetadataRepository metadataRepository,
                               FileAccessRecordRepository accessRecordRepository,
                               FileProperties fileProperties) {
        this.storageService = storageService;
        this.metadataRepository = metadataRepository;
        this.accessRecordRepository = accessRecordRepository;
        this.fileProperties = fileProperties;
    }
    
    /**
     * Download file by ID
     */
    public ResponseEntity<Resource> downloadFile(String fileId, HttpServletRequest request) {
        logger.debug("Download request for file ID: {}", fileId);
        
        // Find photo metadata
        Optional<PhotoMetadata> photoOpt = metadataRepository.findById(fileId);
        if (photoOpt.isEmpty() || !photoOpt.get().getIsActive()) {
            throw new FileNotFoundException("Photo not found with ID: " + fileId);
        }
        
        PhotoMetadata photo = photoOpt.get();
        
        // Check access permissions
        checkDownloadPermission(photo, request);
        
        // Load file
        Path filePath = storageService.loadFileByPath(photo.getFilePath());
        
        try {
            // Record access
            recordFileAccess(fileId, FileAccessRecord.OperationType.DOWNLOAD, request);
            
            // Update last access time
            photo.setLastAccessTime(LocalDateTime.now());
            metadataRepository.save(photo);
            
            // Handle range requests for partial content
            String rangeHeader = request.getHeader(HttpHeaders.RANGE);
            if (rangeHeader != null && fileProperties.getDownload().isEnableRange()) {
                return handleRangeRequest(filePath, photo, rangeHeader, request);
            }
            
            // Full file download
            return createFileResponse(filePath, photo, false);
            
        } catch (IOException e) {
            logger.error("Error downloading file: {}", fileId, e);
            throw new RuntimeException("Error downloading file", e);
        }
    }
    
    /**
     * Download file for preview (compressed/thumbnail)
     */
    public ResponseEntity<Resource> previewFile(String fileId, HttpServletRequest request) {
        logger.debug("Preview request for file ID: {}", fileId);
        
        Optional<PhotoMetadata> photoOpt = metadataRepository.findById(fileId);
        if (photoOpt.isEmpty() || !photoOpt.get().getIsActive()) {
            throw new FileNotFoundException("Photo not found with ID: " + fileId);
        }
        
        PhotoMetadata photo = photoOpt.get();
        
        // Check access permissions
        checkPreviewPermission(photo, request);
        
        try {
            // Record access
            recordFileAccess(fileId, FileAccessRecord.OperationType.PREVIEW, request);
            
            // Try to load thumbnail first, fallback to original
            Path previewPath = null;
            
            if (photo.getThumbnailPath() != null && storageService.fileExists(photo.getThumbnailPath())) {
                previewPath = storageService.loadFileByPath(photo.getThumbnailPath());
            } else {
                // Use original file for preview
                previewPath = storageService.loadFileByPath(photo.getFilePath());
            }
            
            return createPreviewResponse(previewPath, photo);
            
        } catch (IOException e) {
            logger.error("Error generating preview for file: {}", fileId, e);
            throw new RuntimeException("Error generating preview", e);
        }
    }
    
    /**
     * Get file information
     */
    public PhotoMetadata getFileInfo(String fileId, HttpServletRequest request) {
        Optional<PhotoMetadata> photoOpt = metadataRepository.findById(fileId);
        if (photoOpt.isEmpty() || !photoOpt.get().getIsActive()) {
            throw new FileNotFoundException("Photo not found with ID: " + fileId);
        }
        
        PhotoMetadata photo = photoOpt.get();
        
        // Record view access
        recordFileAccess(fileId, FileAccessRecord.OperationType.VIEW, request);
        
        return photo;
    }
    
    /**
     * Stream file content
     */
    public void streamFile(String fileId, OutputStream outputStream, HttpServletRequest request) throws IOException {
        Optional<PhotoMetadata> photoOpt = metadataRepository.findById(fileId);
        if (photoOpt.isEmpty() || !photoOpt.get().getIsActive()) {
            throw new FileNotFoundException("Photo not found with ID: " + fileId);
        }
        
        PhotoMetadata photo = photoOpt.get();
        checkDownloadPermission(photo, request);
        
        Path filePath = storageService.loadFileByPath(photo.getFilePath());
        
        try (InputStream inputStream = Files.newInputStream(filePath);
             BufferedInputStream bufferedInput = new BufferedInputStream(inputStream);
             BufferedOutputStream bufferedOutput = new BufferedOutputStream(outputStream)) {
            
            byte[] buffer = new byte[fileProperties.getDownload().getBufferSize()];
            int bytesRead;
            long totalBytes = 0;
            
            while ((bytesRead = bufferedInput.read(buffer)) != -1) {
                bufferedOutput.write(buffer, 0, bytesRead);
                totalBytes += bytesRead;
            }
            
            bufferedOutput.flush();
            
            // Record successful download
            recordFileAccess(fileId, FileAccessRecord.OperationType.DOWNLOAD, request, totalBytes, 200);
            
            logger.debug("File streamed successfully: {} ({} bytes)", photo.getOriginalName(), totalBytes);
            
        } catch (IOException e) {
            logger.error("Error streaming file: {}", fileId, e);
            recordFileAccess(fileId, FileAccessRecord.OperationType.DOWNLOAD, request, 0L, 500);
            throw e;
        }
    }
    
    // Private helper methods
    
    private ResponseEntity<Resource> handleRangeRequest(Path filePath, PhotoMetadata photo, 
                                                       String rangeHeader, HttpServletRequest request) throws IOException {
        long fileSize = Files.size(filePath);
        
        // Parse range header (simplified - supports single range only)
        HttpRange range = parseRangeHeader(rangeHeader, fileSize);
        
        if (range == null) {
            return createFileResponse(filePath, photo, false);
        }
        
        long start = range.getRangeStart(fileSize);
        long end = range.getRangeEnd(fileSize);
        long contentLength = end - start + 1;
        
        // Create partial content response
        InputStream inputStream = Files.newInputStream(filePath);
        inputStream.skip(start);
        
        // Limit the stream to the requested range
        InputStream rangeStream = new BoundedInputStream(inputStream, contentLength);
        InputStreamResource resource = new InputStreamResource(rangeStream);
        
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + photo.getOriginalName() + "\"");
        headers.add(HttpHeaders.CONTENT_TYPE, photo.getMimeType());
        headers.add(HttpHeaders.CONTENT_LENGTH, String.valueOf(contentLength));
        headers.add(HttpHeaders.CONTENT_RANGE, String.format("bytes %d-%d/%d", start, end, fileSize));
        headers.add(HttpHeaders.ACCEPT_RANGES, "bytes");
        
        // Add cache headers
        addCacheHeaders(headers);
        
        logger.debug("Serving partial content: {} (bytes {}-{}/{})", photo.getOriginalName(), start, end, fileSize);
        
        return ResponseEntity.status(HttpStatus.PARTIAL_CONTENT)
                .headers(headers)
                .body(resource);
    }
    
    private ResponseEntity<Resource> createFileResponse(Path filePath, PhotoMetadata photo, boolean isPreview) throws IOException {
        InputStream inputStream = Files.newInputStream(filePath);
        InputStreamResource resource = new InputStreamResource(inputStream);
        
        HttpHeaders headers = new HttpHeaders();
        
        if (isPreview) {
            headers.add(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"preview_" + photo.getOriginalName() + "\"");
        } else {
            headers.add(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + photo.getOriginalName() + "\"");
        }
        
        headers.add(HttpHeaders.CONTENT_TYPE, photo.getMimeType());
        headers.add(HttpHeaders.CONTENT_LENGTH, String.valueOf(Files.size(filePath)));
        
        if (fileProperties.getDownload().isEnableRange()) {
            headers.add(HttpHeaders.ACCEPT_RANGES, "bytes");
        }
        
        // Add cache headers
        addCacheHeaders(headers);
        
        // Security headers
        headers.add("X-Content-Type-Options", "nosniff");
        headers.add("X-Frame-Options", "DENY");
        
        return ResponseEntity.ok()
                .headers(headers)
                .body(resource);
    }
    
    private ResponseEntity<Resource> createPreviewResponse(Path previewPath, PhotoMetadata photo) throws IOException {
        InputStream inputStream = Files.newInputStream(previewPath);
        InputStreamResource resource = new InputStreamResource(inputStream);
        
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"preview_" + photo.getOriginalName() + "\"");
        headers.add(HttpHeaders.CONTENT_TYPE, "image/jpeg"); // Thumbnails are always JPEG
        headers.add(HttpHeaders.CONTENT_LENGTH, String.valueOf(Files.size(previewPath)));
        
        // Add cache headers for preview
        if (fileProperties.getCache().isEnable()) {
            headers.add(HttpHeaders.CACHE_CONTROL, "public, max-age=" + fileProperties.getCache().getMaxAge());
            headers.add(HttpHeaders.EXPIRES, java.time.Instant.now()
                    .plusSeconds(fileProperties.getCache().getMaxAge()).toString());
        }
        
        // Security headers
        headers.add("X-Content-Type-Options", "nosniff");
        
        return ResponseEntity.ok()
                .headers(headers)
                .body(resource);
    }
    
    private void checkDownloadPermission(PhotoMetadata photo, HttpServletRequest request) {
        // Basic permission check - can be extended for more complex authorization
        String clientIp = getClientIpAddress(request);
        
        // Check for suspicious activity
        checkSuspiciousActivity(clientIp);
        
        // Add more permission checks as needed
        logger.debug("Download permission granted for file: {} to IP: {}", photo.getFileId(), clientIp);
    }
    
    private void checkPreviewPermission(PhotoMetadata photo, HttpServletRequest request) {
        // Preview permissions can be more lenient than download
        String clientIp = getClientIpAddress(request);
        
        // Basic rate limiting check
        checkSuspiciousActivity(clientIp);
        
        logger.debug("Preview permission granted for file: {} to IP: {}", photo.getFileId(), clientIp);
    }
    
    private void checkSuspiciousActivity(String clientIp) {
        // Check for suspicious access patterns (simplified)
        LocalDateTime since = LocalDateTime.now().minusMinutes(10); // Check last 10 minutes
        long accessCount = accessRecordRepository.countByAccessIpAndTimeRange(clientIp, since, LocalDateTime.now());
        
        if (accessCount > 100) { // More than 100 accesses in 10 minutes
            logger.warn("Suspicious activity detected from IP: {} ({} accesses in 10 minutes)", clientIp, accessCount);
            throw new AccessDeniedException("Too many requests from this IP address");
        }
    }
    
    private void recordFileAccess(String fileId, FileAccessRecord.OperationType operation, HttpServletRequest request) {
        recordFileAccess(fileId, operation, request, null, 200);
    }
    
    private void recordFileAccess(String fileId, FileAccessRecord.OperationType operation, 
                                 HttpServletRequest request, Long downloadSize, Integer statusCode) {
        try {
            FileAccessRecord record = new FileAccessRecord(fileId, operation, getClientIpAddress(request));
            record.setUserAgent(request.getHeader("User-Agent"));
            record.setReferer(request.getHeader("Referer"));
            record.setDownloadSize(downloadSize);
            record.setStatusCode(statusCode);
            record.setAccessTime(LocalDateTime.now());
            
            accessRecordRepository.save(record);
            
            // Log to access log
            accessLogger.info("File access: {} {} {} {} {} {}", 
                    operation, fileId, getClientIpAddress(request), 
                    request.getHeader("User-Agent"), statusCode, downloadSize != null ? downloadSize : 0);
                    
        } catch (Exception e) {
            logger.error("Failed to record file access for: {}", fileId, e);
            // Don't throw exception as this is not critical
        }
    }
    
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
    
    private HttpRange parseRangeHeader(String rangeHeader, long fileSize) {
        try {
            List<HttpRange> ranges = HttpRange.parseRanges(rangeHeader);
            if (ranges.isEmpty()) {
                return null;
            }
            return ranges.get(0); // Only handle first range
        } catch (Exception e) {
            logger.warn("Invalid range header: {}", rangeHeader, e);
            return null;
        }
    }
    
    private void addCacheHeaders(HttpHeaders headers) {
        if (fileProperties.getCache().isEnable()) {
            headers.add(HttpHeaders.CACHE_CONTROL, "private, max-age=" + fileProperties.getCache().getMaxAge());
            headers.add(HttpHeaders.EXPIRES, java.time.Instant.now()
                    .plusSeconds(fileProperties.getCache().getMaxAge()).toString());
        } else {
            headers.add(HttpHeaders.CACHE_CONTROL, "no-cache, no-store, must-revalidate");
            headers.add(HttpHeaders.PRAGMA, "no-cache");
            headers.add(HttpHeaders.EXPIRES, "0");
        }
    }
    
    // Helper class for bounded input stream
    private static class BoundedInputStream extends InputStream {
        private final InputStream inputStream;
        private long remaining;
        
        public BoundedInputStream(InputStream inputStream, long maxBytes) {
            this.inputStream = inputStream;
            this.remaining = maxBytes;
        }
        
        @Override
        public int read() throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            int result = inputStream.read();
            if (result >= 0) {
                remaining--;
            }
            return result;
        }
        
        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            if (remaining <= 0) {
                return -1;
            }
            len = (int) Math.min(len, remaining);
            int result = inputStream.read(b, off, len);
            if (result >= 0) {
                remaining -= result;
            }
            return result;
        }
        
        @Override
        public void close() throws IOException {
            inputStream.close();
        }
    }
}
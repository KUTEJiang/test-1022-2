package com.example.photosystem.service;

import com.example.photosystem.config.FileProperties;
import com.example.photosystem.exception.*;
import org.apache.tika.Tika;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Service for file validation and security checks
 */
@Service
public class PhotoValidationService {
    
    private static final Logger logger = LoggerFactory.getLogger(PhotoValidationService.class);
    private static final Logger securityLogger = LoggerFactory.getLogger("com.example.photosystem.security");
    
    private final FileProperties fileProperties;
    private final Tika tika;
    
    // File type mappings for magic number validation
    private static final Map<String, byte[]> FILE_SIGNATURES = new HashMap<>();
    
    static {
        FILE_SIGNATURES.put("jpg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
        FILE_SIGNATURES.put("jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});
        FILE_SIGNATURES.put("png", new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47});
        FILE_SIGNATURES.put("gif", new byte[]{0x47, 0x49, 0x46, 0x38});
        FILE_SIGNATURES.put("bmp", new byte[]{0x42, 0x4D});
        FILE_SIGNATURES.put("webp", new byte[]{0x52, 0x49, 0x46, 0x46});
    }
    
    public PhotoValidationService(FileProperties fileProperties) {
        this.fileProperties = fileProperties;
        this.tika = new Tika();
    }
    
    /**
     * Comprehensive file validation
     */
    public void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("File cannot be null or empty");
        }
        
        logger.debug("Starting validation for file: {}", file.getOriginalFilename());
        
        // Validate file size
        validateFileSize(file);
        
        // Validate file name
        validateFileName(file.getOriginalFilename());
        
        // Validate file type
        validateFileType(file);
        
        // Validate file content
        validateFileContent(file);
        
        logger.info("File validation completed successfully for: {}", file.getOriginalFilename());
    }
    
    /**
     * Validate file size
     */
    private void validateFileSize(MultipartFile file) {
        long maxSize = fileProperties.getUpload().getMaxSize();
        if (file.getSize() > maxSize) {
            String message = String.format("File size %d bytes exceeds maximum allowed size %d bytes", 
                    file.getSize(), maxSize);
            securityLogger.warn("File size validation failed: {}", message);
            throw new FileSizeExceededException(message);
        }
        
        if (file.getSize() == 0) {
            throw new IllegalArgumentException("File is empty");
        }
    }
    
    /**
     * Validate file name for security
     */
    private void validateFileName(String fileName) {
        if (fileName == null || fileName.trim().isEmpty()) {
            throw new IllegalArgumentException("File name cannot be null or empty");
        }
        
        // Check for dangerous characters
        String[] dangerousChars = {"..", "/", "\\", ":", "*", "?", "\"", "<", ">", "|"};
        for (String dangerousChar : dangerousChars) {
            if (fileName.contains(dangerousChar)) {
                String message = "File name contains dangerous characters: " + fileName;
                securityLogger.warn("Dangerous file name detected: {}", fileName);
                throw new SecurityValidationException(message);
            }
        }
        
        // Check file name length
        if (fileName.length() > 255) {
            throw new IllegalArgumentException("File name is too long (max 255 characters)");
        }
    }
    
    /**
     * Validate file type using multiple methods
     */
    private void validateFileType(MultipartFile file) {
        String fileName = file.getOriginalFilename();
        if (fileName == null) {
            throw new IllegalArgumentException("File name is required");
        }
        
        // Extract file extension
        String extension = getFileExtension(fileName).toLowerCase();
        Set<String> allowedTypes = fileProperties.getUpload().getAllowedTypes();
        
        // Check extension whitelist
        if (!allowedTypes.contains(extension)) {
            String message = String.format("File type '%s' is not supported. Allowed types: %s", 
                    extension, allowedTypes);
            securityLogger.warn("Unsupported file type: {} for file: {}", extension, fileName);
            throw new FileTypeNotSupportedException(message);
        }
        
        // Validate MIME type
        String contentType = file.getContentType();
        if (!isValidImageMimeType(contentType)) {
            String message = String.format("Invalid MIME type: %s for file: %s", contentType, fileName);
            securityLogger.warn("Invalid MIME type: {} for file: {}", contentType, fileName);
            throw new FileTypeNotSupportedException(message);
        }
        
        // Validate file signature (magic numbers)
        try {
            validateFileSignature(file, extension);
        } catch (IOException e) {
            logger.error("Error reading file signature for: {}", fileName, e);
            throw new SecurityValidationException("Unable to validate file signature");
        }
    }
    
    /**
     * Validate file content using Apache Tika
     */
    private void validateFileContent(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            String detectedMimeType = tika.detect(inputStream);
            
            if (!isValidImageMimeType(detectedMimeType)) {
                String message = String.format("File content validation failed. Detected MIME type: %s", 
                        detectedMimeType);
                securityLogger.warn("Content validation failed for file: {} - detected MIME: {}", 
                        file.getOriginalFilename(), detectedMimeType);
                throw new SecurityValidationException(message);
            }
            
            logger.debug("Content validation passed for file: {} - MIME type: {}", 
                    file.getOriginalFilename(), detectedMimeType);
            
        } catch (IOException e) {
            logger.error("Error validating file content for: {}", file.getOriginalFilename(), e);
            throw new SecurityValidationException("Unable to validate file content");
        }
    }
    
    /**
     * Validate file signature (magic numbers)
     */
    private void validateFileSignature(MultipartFile file, String extension) throws IOException {
        byte[] signature = FILE_SIGNATURES.get(extension);
        if (signature == null) {
            return; // No signature to validate for this extension
        }
        
        try (InputStream inputStream = file.getInputStream()) {
            byte[] fileHeader = new byte[signature.length];
            int bytesRead = inputStream.read(fileHeader);
            
            if (bytesRead < signature.length) {
                throw new SecurityValidationException("File is too small to contain valid signature");
            }
            
            // For JPEG, we only check the first 3 bytes as the 4th byte can vary
            int compareLength = extension.equals("jpg") || extension.equals("jpeg") ? 3 : signature.length;
            
            if (!Arrays.equals(Arrays.copyOf(fileHeader, compareLength), 
                              Arrays.copyOf(signature, compareLength))) {
                String message = String.format("File signature mismatch for extension: %s", extension);
                securityLogger.warn("File signature validation failed for: {} - expected: {} but got: {}", 
                        file.getOriginalFilename(), 
                        Arrays.toString(signature), 
                        Arrays.toString(fileHeader));
                throw new SecurityValidationException(message);
            }
        }
    }
    
    /**
     * Check if MIME type is valid for images
     */
    private boolean isValidImageMimeType(String mimeType) {
        if (mimeType == null) {
            return false;
        }
        
        String[] validMimeTypes = {
            "image/jpeg", "image/jpg", "image/png", "image/gif", 
            "image/bmp", "image/webp", "image/x-ms-bmp"
        };
        
        return Arrays.asList(validMimeTypes).contains(mimeType.toLowerCase());
    }
    
    /**
     * Extract file extension from filename
     */
    private String getFileExtension(String fileName) {
        int lastDotIndex = fileName.lastIndexOf('.');
        if (lastDotIndex == -1 || lastDotIndex == fileName.length() - 1) {
            return "";
        }
        return fileName.substring(lastDotIndex + 1);
    }
    
    /**
     * Get detected MIME type using Tika
     */
    public String detectMimeType(MultipartFile file) {
        try (InputStream inputStream = file.getInputStream()) {
            return tika.detect(inputStream);
        } catch (IOException e) {
            logger.error("Error detecting MIME type for file: {}", file.getOriginalFilename(), e);
            return file.getContentType();
        }
    }
}
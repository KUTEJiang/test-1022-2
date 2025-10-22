package com.example.photosystem.exception;

import com.example.photosystem.dto.ApiResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Global exception handler for the photo system
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    
    private static final Logger logger = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final Logger securityLogger = LoggerFactory.getLogger("com.example.photosystem.security");
    
    /**
     * Handle PhotoSystemException and its subclasses
     */
    @ExceptionHandler(PhotoSystemException.class)
    public ResponseEntity<ApiResponse<Void>> handlePhotoSystemException(PhotoSystemException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        logger.error("PhotoSystemException [TraceId: {}]: {}", traceId, ex.getMessage(), ex);
        
        ApiResponse<Void> response = ApiResponse.error(ex.getMessage(), ex.getErrorCode());
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        HttpStatus status = getHttpStatusForException(ex);
        
        return ResponseEntity.status(status).body(response);
    }
    
    /**
     * Handle file type not supported exception
     */
    @ExceptionHandler(FileTypeNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleFileTypeNotSupportedException(FileTypeNotSupportedException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        securityLogger.warn("File type validation failed [TraceId: {}]: {}", traceId, ex.getMessage());
        
        ApiResponse<Void> response = ApiResponse.error(ex.getMessage(), ex.getErrorCode());
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.badRequest().body(response);
    }
    
    /**
     * Handle file size exceeded exception
     */
    @ExceptionHandler(FileSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleFileSizeExceededException(FileSizeExceededException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        logger.warn("File size limit exceeded [TraceId: {}]: {}", traceId, ex.getMessage());
        
        ApiResponse<Void> response = ApiResponse.error(ex.getMessage(), ex.getErrorCode());
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(response);
    }
    
    /**
     * Handle file not found exception
     */
    @ExceptionHandler(FileNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleFileNotFoundException(FileNotFoundException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        logger.warn("File not found [TraceId: {}]: {}", traceId, ex.getMessage());
        
        ApiResponse<Void> response = ApiResponse.error(ex.getMessage(), ex.getErrorCode());
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.notFound().build();
    }
    
    /**
     * Handle access denied exception
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiResponse<Void>> handleAccessDeniedException(AccessDeniedException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        securityLogger.warn("Access denied [TraceId: {}]: {} from IP: {}", 
                traceId, ex.getMessage(), getClientIpAddress(request));
        
        ApiResponse<Void> response = ApiResponse.error(ex.getMessage(), ex.getErrorCode());
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }
    
    /**
     * Handle security validation exception
     */
    @ExceptionHandler(SecurityValidationException.class)
    public ResponseEntity<ApiResponse<Void>> handleSecurityValidationException(SecurityValidationException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        securityLogger.error("Security validation failed [TraceId: {}]: {} from IP: {}", 
                traceId, ex.getMessage(), getClientIpAddress(request));
        
        ApiResponse<Void> response = ApiResponse.error("Security validation failed", ex.getErrorCode());
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(response);
    }
    
    /**
     * Handle duplicate file exception
     */
    @ExceptionHandler(DuplicateFileException.class)
    public ResponseEntity<ApiResponse<Void>> handleDuplicateFileException(DuplicateFileException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        logger.info("Duplicate file detected [TraceId: {}]: {}", traceId, ex.getMessage());
        
        ApiResponse<Void> response = ApiResponse.error(ex.getMessage(), ex.getErrorCode());
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.status(HttpStatus.CONFLICT).body(response);
    }
    
    /**
     * Handle max upload size exceeded (Spring's built-in exception)
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ApiResponse<Void>> handleMaxUploadSizeExceededException(MaxUploadSizeExceededException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        logger.warn("Max upload size exceeded [TraceId: {}]: {}", traceId, ex.getMessage());
        
        String message = "File size exceeds the maximum allowed limit";
        ApiResponse<Void> response = ApiResponse.error(message, "FILE_SIZE_EXCEEDED");
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(response);
    }
    
    /**
     * Handle validation errors
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleValidationExceptions(MethodArgumentNotValidException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        logger.warn("Validation failed [TraceId: {}]", traceId);
        
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getAllErrors().forEach((error) -> {
            String fieldName = ((FieldError) error).getField();
            String errorMessage = error.getDefaultMessage();
            errors.put(fieldName, errorMessage);
        });
        
        ApiResponse<Map<String, String>> response = ApiResponse.error("Validation failed", "VALIDATION_ERROR", errors);
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.badRequest().body(response);
    }
    
    /**
     * Handle illegal argument exception
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiResponse<Void>> handleIllegalArgumentException(IllegalArgumentException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        logger.warn("Invalid argument [TraceId: {}]: {}", traceId, ex.getMessage());
        
        ApiResponse<Void> response = ApiResponse.error(ex.getMessage(), "INVALID_ARGUMENT");
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.badRequest().body(response);
    }
    
    /**
     * Handle generic runtime exceptions
     */
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ApiResponse<Void>> handleRuntimeException(RuntimeException ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        logger.error("Runtime exception [TraceId: {}]: {}", traceId, ex.getMessage(), ex);
        
        ApiResponse<Void> response = ApiResponse.error("An error occurred while processing your request", "INTERNAL_ERROR");
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
    
    /**
     * Handle all other exceptions
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleGenericException(Exception ex, WebRequest request) {
        String traceId = UUID.randomUUID().toString();
        
        logger.error("Unexpected exception [TraceId: {}]: {}", traceId, ex.getMessage(), ex);
        
        ApiResponse<Void> response = ApiResponse.error("An unexpected error occurred", "UNEXPECTED_ERROR");
        response.setTraceId(traceId);
        response.setPath(getRequestPath(request));
        
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(response);
    }
    
    // Private helper methods
    
    private HttpStatus getHttpStatusForException(PhotoSystemException ex) {
        String errorCode = ex.getErrorCode();
        
        switch (errorCode) {
            case "FILE_NOT_FOUND":
                return HttpStatus.NOT_FOUND;
            case "FILE_TYPE_NOT_SUPPORTED":
            case "INVALID_ARGUMENT":
                return HttpStatus.BAD_REQUEST;
            case "FILE_SIZE_EXCEEDED":
                return HttpStatus.PAYLOAD_TOO_LARGE;
            case "ACCESS_DENIED":
            case "SECURITY_VALIDATION_FAILED":
                return HttpStatus.FORBIDDEN;
            case "DUPLICATE_FILE":
                return HttpStatus.CONFLICT;
            case "FILE_STORAGE_ERROR":
            default:
                return HttpStatus.INTERNAL_SERVER_ERROR;
        }
    }
    
    private String getRequestPath(WebRequest request) {
        return request.getDescription(false).replace("uri=", "");
    }
    
    private String getClientIpAddress(WebRequest request) {
        String xForwardedFor = request.getHeader("X-Forwarded-For");
        if (xForwardedFor != null && !xForwardedFor.isEmpty()) {
            return xForwardedFor.split(",")[0].trim();
        }
        
        String xRealIp = request.getHeader("X-Real-IP");
        if (xRealIp != null && !xRealIp.isEmpty()) {
            return xRealIp;
        }
        
        // Fallback to getting from description (not ideal but works for logging)
        return "unknown";
    }
}
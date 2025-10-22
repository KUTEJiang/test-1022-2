package com.example.photosystem.exception;

/**
 * Custom exceptions for the photo system
 */
public class PhotoSystemException extends RuntimeException {
    
    private final String errorCode;
    
    public PhotoSystemException(String message) {
        super(message);
        this.errorCode = "GENERAL_ERROR";
    }
    
    public PhotoSystemException(String message, String errorCode) {
        super(message);
        this.errorCode = errorCode;
    }
    
    public PhotoSystemException(String message, Throwable cause) {
        super(message, cause);
        this.errorCode = "GENERAL_ERROR";
    }
    
    public PhotoSystemException(String message, String errorCode, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
    
    public String getErrorCode() {
        return errorCode;
    }
}

// Specific exception classes
class FileTypeNotSupportedException extends PhotoSystemException {
    public FileTypeNotSupportedException(String message) {
        super(message, "FILE_TYPE_NOT_SUPPORTED");
    }
}

class FileSizeExceededException extends PhotoSystemException {
    public FileSizeExceededException(String message) {
        super(message, "FILE_SIZE_EXCEEDED");
    }
}

class FileNotFoundException extends PhotoSystemException {
    public FileNotFoundException(String message) {
        super(message, "FILE_NOT_FOUND");
    }
}

class FileStorageException extends PhotoSystemException {
    public FileStorageException(String message) {
        super(message, "FILE_STORAGE_ERROR");
    }
    
    public FileStorageException(String message, Throwable cause) {
        super(message, "FILE_STORAGE_ERROR", cause);
    }
}

class SecurityValidationException extends PhotoSystemException {
    public SecurityValidationException(String message) {
        super(message, "SECURITY_VALIDATION_FAILED");
    }
}

class AccessDeniedException extends PhotoSystemException {
    public AccessDeniedException(String message) {
        super(message, "ACCESS_DENIED");
    }
}

class DuplicateFileException extends PhotoSystemException {
    public DuplicateFileException(String message) {
        super(message, "DUPLICATE_FILE");
    }
}
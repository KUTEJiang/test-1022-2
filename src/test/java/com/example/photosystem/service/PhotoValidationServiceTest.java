package com.example.photosystem.service;

import com.example.photosystem.config.FileProperties;
import com.example.photosystem.exception.FileSizeExceededException;
import com.example.photosystem.exception.FileTypeNotSupportedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Unit tests for PhotoValidationService
 */
@ExtendWith(MockitoExtension.class)
class PhotoValidationServiceTest {
    
    @Mock
    private FileProperties fileProperties;
    
    @Mock
    private FileProperties.Upload uploadProperties;
    
    @InjectMocks
    private PhotoValidationService validationService;
    
    @BeforeEach
    void setUp() {
        when(fileProperties.getUpload()).thenReturn(uploadProperties);
        when(uploadProperties.getMaxSize()).thenReturn(10485760L); // 10MB
        when(uploadProperties.getAllowedTypes()).thenReturn(Set.of("jpg", "jpeg", "png", "gif", "bmp", "webp"));
    }
    
    @Test
    void validateFile_ValidJpegFile_ShouldPass() {
        // Arrange
        byte[] jpegHeader = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0};
        MockMultipartFile validFile = new MockMultipartFile(
                "file", 
                "test.jpg", 
                "image/jpeg", 
                jpegHeader
        );
        
        // Act & Assert
        assertDoesNotThrow(() -> validationService.validateFile(validFile));
    }
    
    @Test
    void validateFile_FileTooLarge_ShouldThrowException() {
        // Arrange
        byte[] largeData = new byte[11 * 1024 * 1024]; // 11MB
        MockMultipartFile largeFile = new MockMultipartFile(
                "file", 
                "large.jpg", 
                "image/jpeg", 
                largeData
        );
        
        // Act & Assert
        assertThrows(FileSizeExceededException.class, () -> validationService.validateFile(largeFile));
    }
    
    @Test
    void validateFile_UnsupportedFileType_ShouldThrowException() {
        // Arrange
        MockMultipartFile unsupportedFile = new MockMultipartFile(
                "file", 
                "test.txt", 
                "text/plain", 
                "Hello World".getBytes()
        );
        
        // Act & Assert
        assertThrows(FileTypeNotSupportedException.class, () -> validationService.validateFile(unsupportedFile));
    }
    
    @Test
    void validateFile_EmptyFile_ShouldThrowException() {
        // Arrange
        MockMultipartFile emptyFile = new MockMultipartFile(
                "file", 
                "empty.jpg", 
                "image/jpeg", 
                new byte[0]
        );
        
        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> validationService.validateFile(emptyFile));
    }
    
    @Test
    void validateFile_NullFile_ShouldThrowException() {
        // Act & Assert
        assertThrows(IllegalArgumentException.class, () -> validationService.validateFile(null));
    }
}
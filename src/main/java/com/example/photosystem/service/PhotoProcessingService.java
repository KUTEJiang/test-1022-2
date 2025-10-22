package com.example.photosystem.service;

import com.example.photosystem.config.FileProperties;
import com.example.photosystem.exception.FileStorageException;
import net.coobird.thumbnailator.Thumbnails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;

/**
 * Service for image processing operations
 */
@Service
public class PhotoProcessingService {
    
    private static final Logger logger = LoggerFactory.getLogger(PhotoProcessingService.class);
    
    private final FileProperties fileProperties;
    
    public PhotoProcessingService(FileProperties fileProperties) {
        this.fileProperties = fileProperties;
    }
    
    /**
     * Generate thumbnail for image
     */
    @Async("fileProcessingExecutor")
    public CompletableFuture<byte[]> generateThumbnail(Path imagePath, String originalName) {
        try {
            logger.debug("Generating thumbnail for: {}", originalName);
            
            BufferedImage originalImage = ImageIO.read(Files.newInputStream(imagePath));
            if (originalImage == null) {
                throw new FileStorageException("Unable to read image file: " + originalName);
            }
            
            // Calculate thumbnail dimensions maintaining aspect ratio
            Dimension thumbnailSize = calculateThumbnailSize(
                    originalImage.getWidth(), 
                    originalImage.getHeight(),
                    fileProperties.getPreview().getMaxWidth(),
                    fileProperties.getPreview().getMaxHeight());
            
            // Generate thumbnail using Thumbnailator
            ByteArrayOutputStream thumbnailOutput = new ByteArrayOutputStream();
            Thumbnails.of(originalImage)
                    .size(thumbnailSize.width, thumbnailSize.height)
                    .outputQuality(fileProperties.getPreview().getQuality())
                    .outputFormat("jpg")
                    .toOutputStream(thumbnailOutput);
            
            byte[] thumbnailData = thumbnailOutput.toByteArray();
            
            logger.info("Thumbnail generated successfully for: {} ({}x{} -> {}x{})", 
                    originalName, 
                    originalImage.getWidth(), originalImage.getHeight(),
                    thumbnailSize.width, thumbnailSize.height);
            
            return CompletableFuture.completedFuture(thumbnailData);
            
        } catch (IOException e) {
            logger.error("Failed to generate thumbnail for: {}", originalName, e);
            throw new FileStorageException("Failed to generate thumbnail", e);
        }
    }
    
    /**
     * Generate thumbnail synchronously
     */
    public byte[] generateThumbnailSync(Path imagePath, String originalName) {
        try {
            logger.debug("Generating thumbnail synchronously for: {}", originalName);
            
            BufferedImage originalImage = ImageIO.read(Files.newInputStream(imagePath));
            if (originalImage == null) {
                throw new FileStorageException("Unable to read image file: " + originalName);
            }
            
            Dimension thumbnailSize = calculateThumbnailSize(
                    originalImage.getWidth(), 
                    originalImage.getHeight(),
                    fileProperties.getPreview().getMaxWidth(),
                    fileProperties.getPreview().getMaxHeight());
            
            ByteArrayOutputStream thumbnailOutput = new ByteArrayOutputStream();
            Thumbnails.of(originalImage)
                    .size(thumbnailSize.width, thumbnailSize.height)
                    .outputQuality(fileProperties.getPreview().getQuality())
                    .outputFormat("jpg")
                    .toOutputStream(thumbnailOutput);
            
            return thumbnailOutput.toByteArray();
            
        } catch (IOException e) {
            logger.error("Failed to generate thumbnail for: {}", originalName, e);
            throw new FileStorageException("Failed to generate thumbnail", e);
        }
    }
    
    /**
     * Compress image if it's too large
     */
    @Async("fileProcessingExecutor")
    public CompletableFuture<byte[]> compressImage(Path imagePath, String originalName, float quality) {
        try {
            logger.debug("Compressing image: {} with quality: {}", originalName, quality);
            
            BufferedImage originalImage = ImageIO.read(Files.newInputStream(imagePath));
            if (originalImage == null) {
                throw new FileStorageException("Unable to read image file: " + originalName);
            }
            
            ByteArrayOutputStream compressedOutput = new ByteArrayOutputStream();
            Thumbnails.of(originalImage)
                    .scale(1.0) // Keep original size
                    .outputQuality(quality)
                    .outputFormat("jpg")
                    .toOutputStream(compressedOutput);
            
            byte[] compressedData = compressedOutput.toByteArray();
            
            logger.info("Image compressed successfully: {} ({}KB -> {}KB)", 
                    originalName, 
                    Files.size(imagePath) / 1024,
                    compressedData.length / 1024);
            
            return CompletableFuture.completedFuture(compressedData);
            
        } catch (IOException e) {
            logger.error("Failed to compress image: {}", originalName, e);
            throw new FileStorageException("Failed to compress image", e);
        }
    }
    
    /**
     * Get image dimensions
     */
    public Dimension getImageDimensions(Path imagePath) {
        try (InputStream imageStream = Files.newInputStream(imagePath)) {
            BufferedImage image = ImageIO.read(imageStream);
            if (image == null) {
                return new Dimension(0, 0);
            }
            return new Dimension(image.getWidth(), image.getHeight());
            
        } catch (IOException e) {
            logger.error("Failed to get image dimensions for: {}", imagePath, e);
            return new Dimension(0, 0);
        }
    }
    
    /**
     * Get image dimensions from InputStream
     */
    public Dimension getImageDimensions(InputStream imageStream) {
        try {
            BufferedImage image = ImageIO.read(imageStream);
            if (image == null) {
                return new Dimension(0, 0);
            }
            return new Dimension(image.getWidth(), image.getHeight());
            
        } catch (IOException e) {
            logger.error("Failed to get image dimensions from stream", e);
            return new Dimension(0, 0);
        }
    }
    
    /**
     * Resize image to specific dimensions
     */
    public byte[] resizeImage(Path imagePath, int width, int height, String format) {
        try {
            logger.debug("Resizing image: {} to {}x{}", imagePath.getFileName(), width, height);
            
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            Thumbnails.of(Files.newInputStream(imagePath))
                    .size(width, height)
                    .outputFormat(format)
                    .toOutputStream(output);
            
            return output.toByteArray();
            
        } catch (IOException e) {
            logger.error("Failed to resize image: {}", imagePath, e);
            throw new FileStorageException("Failed to resize image", e);
        }
    }
    
    /**
     * Create image with watermark
     */
    public byte[] addWatermark(Path imagePath, String watermarkText) {
        try {
            BufferedImage originalImage = ImageIO.read(Files.newInputStream(imagePath));
            if (originalImage == null) {
                throw new FileStorageException("Unable to read image file");
            }
            
            // Create a copy of the original image
            BufferedImage watermarkedImage = new BufferedImage(
                    originalImage.getWidth(), 
                    originalImage.getHeight(), 
                    BufferedImage.TYPE_INT_RGB);
            
            Graphics2D g2d = watermarkedImage.createGraphics();
            
            // Draw original image
            g2d.drawImage(originalImage, 0, 0, null);
            
            // Configure watermark
            g2d.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.3f));
            g2d.setColor(Color.WHITE);
            g2d.setFont(new Font("Arial", Font.BOLD, 24));
            
            // Calculate watermark position (bottom right)
            FontMetrics fontMetrics = g2d.getFontMetrics();
            int textWidth = fontMetrics.stringWidth(watermarkText);
            int textHeight = fontMetrics.getHeight();
            
            int x = originalImage.getWidth() - textWidth - 20;
            int y = originalImage.getHeight() - 20;
            
            // Draw watermark
            g2d.drawString(watermarkText, x, y);
            g2d.dispose();
            
            // Convert to byte array
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            ImageIO.write(watermarkedImage, "jpg", output);
            
            logger.debug("Watermark added to image: {}", imagePath.getFileName());
            return output.toByteArray();
            
        } catch (IOException e) {
            logger.error("Failed to add watermark to image: {}", imagePath, e);
            throw new FileStorageException("Failed to add watermark", e);
        }
    }
    
    /**
     * Optimize image for web display
     */
    public byte[] optimizeForWeb(Path imagePath, String originalName) {
        try {
            BufferedImage originalImage = ImageIO.read(Files.newInputStream(imagePath));
            if (originalImage == null) {
                throw new FileStorageException("Unable to read image file: " + originalName);
            }
            
            // Determine if resizing is needed
            int maxDimension = 1920; // Max dimension for web display
            boolean needsResize = originalImage.getWidth() > maxDimension || 
                                 originalImage.getHeight() > maxDimension;
            
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            
            if (needsResize) {
                // Calculate new dimensions maintaining aspect ratio
                Dimension newSize = calculateThumbnailSize(
                        originalImage.getWidth(), 
                        originalImage.getHeight(),
                        maxDimension, maxDimension);
                
                Thumbnails.of(originalImage)
                        .size(newSize.width, newSize.height)
                        .outputQuality(0.85f)
                        .outputFormat("jpg")
                        .toOutputStream(output);
                        
                logger.debug("Image optimized for web: {} ({}x{} -> {}x{})", 
                        originalName,
                        originalImage.getWidth(), originalImage.getHeight(),
                        newSize.width, newSize.height);
            } else {
                // Just compress without resizing
                Thumbnails.of(originalImage)
                        .scale(1.0)
                        .outputQuality(0.85f)
                        .outputFormat("jpg")
                        .toOutputStream(output);
                        
                logger.debug("Image compressed for web: {}", originalName);
            }
            
            return output.toByteArray();
            
        } catch (IOException e) {
            logger.error("Failed to optimize image for web: {}", originalName, e);
            throw new FileStorageException("Failed to optimize image", e);
        }
    }
    
    /**
     * Check if image needs processing
     */
    public boolean needsProcessing(Dimension imageDimensions, long fileSize) {
        int maxDimension = Math.max(
                fileProperties.getPreview().getMaxWidth(),
                fileProperties.getPreview().getMaxHeight());
        
        long maxSize = fileProperties.getUpload().getMaxSize();
        
        return imageDimensions.width > maxDimension || 
               imageDimensions.height > maxDimension ||
               fileSize > maxSize * 0.8; // Process if file is 80% of max size
    }
    
    // Private helper methods
    
    /**
     * Calculate thumbnail size maintaining aspect ratio
     */
    private Dimension calculateThumbnailSize(int originalWidth, int originalHeight, 
                                           int maxWidth, int maxHeight) {
        double aspectRatio = (double) originalWidth / originalHeight;
        
        int thumbnailWidth = maxWidth;
        int thumbnailHeight = maxHeight;
        
        if (originalWidth > originalHeight) {
            // Landscape orientation
            thumbnailHeight = (int) (maxWidth / aspectRatio);
            if (thumbnailHeight > maxHeight) {
                thumbnailHeight = maxHeight;
                thumbnailWidth = (int) (maxHeight * aspectRatio);
            }
        } else {
            // Portrait orientation
            thumbnailWidth = (int) (maxHeight * aspectRatio);
            if (thumbnailWidth > maxWidth) {
                thumbnailWidth = maxWidth;
                thumbnailHeight = (int) (maxWidth / aspectRatio);
            }
        }
        
        return new Dimension(thumbnailWidth, thumbnailHeight);
    }
    
    /**
     * Image processing result
     */
    public static class ProcessingResult {
        private byte[] data;
        private Dimension dimensions;
        private long originalSize;
        private long processedSize;
        private String format;
        
        public ProcessingResult(byte[] data, Dimension dimensions, long originalSize, String format) {
            this.data = data;
            this.dimensions = dimensions;
            this.originalSize = originalSize;
            this.processedSize = data.length;
            this.format = format;
        }
        
        // Getters
        public byte[] getData() { return data; }
        public Dimension getDimensions() { return dimensions; }
        public long getOriginalSize() { return originalSize; }
        public long getProcessedSize() { return processedSize; }
        public String getFormat() { return format; }
        
        public double getCompressionRatio() {
            return originalSize > 0 ? (double) processedSize / originalSize : 1.0;
        }
    }
}
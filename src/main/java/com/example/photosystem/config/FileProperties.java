package com.example.photosystem.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.Set;

/**
 * File upload configuration properties
 */
@Component
@ConfigurationProperties(prefix = "file")
@Validated
public class FileProperties {
    
    private Upload upload = new Upload();
    private Download download = new Download();
    private Preview preview = new Preview();
    private Cache cache = new Cache();
    private Cleanup cleanup = new Cleanup();
    
    // Nested classes for different configuration sections
    public static class Upload {
        @NotNull
        private String path = "./uploads";
        
        @Positive
        private long maxSize = 10485760L; // 10MB
        
        @Positive
        private long maxRequestSize = 52428800L; // 50MB
        
        private Set<String> allowedTypes = Set.of("jpg", "jpeg", "png", "gif", "bmp", "webp");
        
        private String tempPath = "./uploads/temp";
        
        // Getters and Setters
        public String getPath() { return path; }
        public void setPath(String path) { this.path = path; }
        
        public long getMaxSize() { return maxSize; }
        public void setMaxSize(long maxSize) { this.maxSize = maxSize; }
        
        public long getMaxRequestSize() { return maxRequestSize; }
        public void setMaxRequestSize(long maxRequestSize) { this.maxRequestSize = maxRequestSize; }
        
        public Set<String> getAllowedTypes() { return allowedTypes; }
        public void setAllowedTypes(Set<String> allowedTypes) { this.allowedTypes = allowedTypes; }
        
        public String getTempPath() { return tempPath; }
        public void setTempPath(String tempPath) { this.tempPath = tempPath; }
    }
    
    public static class Download {
        private boolean enableRange = true;
        private int bufferSize = 8192;
        
        public boolean isEnableRange() { return enableRange; }
        public void setEnableRange(boolean enableRange) { this.enableRange = enableRange; }
        
        public int getBufferSize() { return bufferSize; }
        public void setBufferSize(int bufferSize) { this.bufferSize = bufferSize; }
    }
    
    public static class Preview {
        private int maxWidth = 800;
        private int maxHeight = 600;
        private float quality = 0.8f;
        
        public int getMaxWidth() { return maxWidth; }
        public void setMaxWidth(int maxWidth) { this.maxWidth = maxWidth; }
        
        public int getMaxHeight() { return maxHeight; }
        public void setMaxHeight(int maxHeight) { this.maxHeight = maxHeight; }
        
        public float getQuality() { return quality; }
        public void setQuality(float quality) { this.quality = quality; }
    }
    
    public static class Cache {
        private boolean enable = true;
        private long maxAge = 3600L; // 1 hour
        
        public boolean isEnable() { return enable; }
        public void setEnable(boolean enable) { this.enable = enable; }
        
        public long getMaxAge() { return maxAge; }
        public void setMaxAge(long maxAge) { this.maxAge = maxAge; }
    }
    
    public static class Cleanup {
        private boolean enable = true;
        private int retentionDays = 30;
        
        public boolean isEnable() { return enable; }
        public void setEnable(boolean enable) { this.enable = enable; }
        
        public int getRetentionDays() { return retentionDays; }
        public void setRetentionDays(int retentionDays) { this.retentionDays = retentionDays; }
    }
    
    // Main getters and setters
    public Upload getUpload() { return upload; }
    public void setUpload(Upload upload) { this.upload = upload; }
    
    public Download getDownload() { return download; }
    public void setDownload(Download download) { this.download = download; }
    
    public Preview getPreview() { return preview; }
    public void setPreview(Preview preview) { this.preview = preview; }
    
    public Cache getCache() { return cache; }
    public void setCache(Cache cache) { this.cache = cache; }
    
    public Cleanup getCleanup() { return cleanup; }
    public void setCleanup(Cleanup cleanup) { this.cleanup = cleanup; }
}
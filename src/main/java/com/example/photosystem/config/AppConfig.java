package com.example.photosystem.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.File;
import java.util.concurrent.Executor;

/**
 * Application configuration
 */
@Configuration
@EnableAsync
@EnableScheduling
@EnableConfigurationProperties(FileProperties.class)
public class AppConfig implements WebMvcConfigurer {
    
    private final FileProperties fileProperties;
    
    public AppConfig(FileProperties fileProperties) {
        this.fileProperties = fileProperties;
    }
    
    /**
     * Configure CORS for the application
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
    
    /**
     * Configure thread pool for async operations
     */
    @Bean(name = "fileProcessingExecutor")
    public Executor fileProcessingExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(20);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("FileProcessor-");
        executor.setRejectedExecutionHandler(new java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy());
        executor.initialize();
        return executor;
    }
    
    /**
     * Initialize upload directories
     */
    @Bean
    public void initializeDirectories() {
        // Create upload directories if they don't exist
        createDirectoryIfNotExists(fileProperties.getUpload().getPath());
        createDirectoryIfNotExists(fileProperties.getUpload().getTempPath());
        createDirectoryIfNotExists(fileProperties.getUpload().getPath() + "/thumbnails");
        createDirectoryIfNotExists("./logs");
    }
    
    private void createDirectoryIfNotExists(String path) {
        File directory = new File(path);
        if (!directory.exists()) {
            boolean created = directory.mkdirs();
            if (created) {
                System.out.println("Created directory: " + path);
            } else {
                System.err.println("Failed to create directory: " + path);
            }
        }
    }
}
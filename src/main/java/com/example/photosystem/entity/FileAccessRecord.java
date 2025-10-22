package com.example.photosystem.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * File access record entity for tracking file access history
 */
@Entity
@Table(name = "file_access_record")
public class FileAccessRecord {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long accessId;
    
    @Column(name = "file_id", nullable = false, length = 36)
    private String fileId;
    
    @Column(name = "access_time", nullable = false)
    private LocalDateTime accessTime;
    
    @Column(name = "access_ip", length = 45)
    private String accessIp;
    
    @Column(name = "user_agent", length = 500)
    private String userAgent;
    
    @Enumerated(EnumType.STRING)
    @Column(name = "operation", nullable = false, length = 20)
    private OperationType operation;
    
    @Column(name = "user_id", length = 50)
    private String userId;
    
    @Column(name = "session_id", length = 100)
    private String sessionId;
    
    @Column(name = "referer", length = 500)
    private String referer;
    
    @Column(name = "download_size")
    private Long downloadSize;
    
    @Column(name = "status_code")
    private Integer statusCode;
    
    // Constructors
    public FileAccessRecord() {}
    
    public FileAccessRecord(String fileId, OperationType operation, String accessIp) {
        this.fileId = fileId;
        this.operation = operation;
        this.accessIp = accessIp;
        this.accessTime = LocalDateTime.now();
    }
    
    // Enum for operation types
    public enum OperationType {
        VIEW, DOWNLOAD, PREVIEW, DELETE, UPLOAD
    }
    
    // Getters and Setters
    public Long getAccessId() { return accessId; }
    public void setAccessId(Long accessId) { this.accessId = accessId; }
    
    public String getFileId() { return fileId; }
    public void setFileId(String fileId) { this.fileId = fileId; }
    
    public LocalDateTime getAccessTime() { return accessTime; }
    public void setAccessTime(LocalDateTime accessTime) { this.accessTime = accessTime; }
    
    public String getAccessIp() { return accessIp; }
    public void setAccessIp(String accessIp) { this.accessIp = accessIp; }
    
    public String getUserAgent() { return userAgent; }
    public void setUserAgent(String userAgent) { this.userAgent = userAgent; }
    
    public OperationType getOperation() { return operation; }
    public void setOperation(OperationType operation) { this.operation = operation; }
    
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    
    public String getSessionId() { return sessionId; }
    public void setSessionId(String sessionId) { this.sessionId = sessionId; }
    
    public String getReferer() { return referer; }
    public void setReferer(String referer) { this.referer = referer; }
    
    public Long getDownloadSize() { return downloadSize; }
    public void setDownloadSize(Long downloadSize) { this.downloadSize = downloadSize; }
    
    public Integer getStatusCode() { return statusCode; }
    public void setStatusCode(Integer statusCode) { this.statusCode = statusCode; }
    
    @Override
    public String toString() {
        return "FileAccessRecord{" +
                "accessId=" + accessId +
                ", fileId='" + fileId + '\'' +
                ", accessTime=" + accessTime +
                ", accessIp='" + accessIp + '\'' +
                ", operation=" + operation +
                ", userId='" + userId + '\'' +
                '}';
    }
}
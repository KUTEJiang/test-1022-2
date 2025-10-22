package com.example.photosystem.repository;

import com.example.photosystem.entity.FileAccessRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Repository for FileAccessRecord entity
 */
@Repository
public interface FileAccessRecordRepository extends JpaRepository<FileAccessRecord, Long> {
    
    /**
     * Find access records by file ID
     */
    Page<FileAccessRecord> findByFileIdOrderByAccessTimeDesc(String fileId, Pageable pageable);
    
    /**
     * Find access records by operation type
     */
    List<FileAccessRecord> findByOperationAndAccessTimeBetween(
            FileAccessRecord.OperationType operation, 
            LocalDateTime startTime, 
            LocalDateTime endTime);
    
    /**
     * Find recent access records for a file
     */
    @Query("SELECT r FROM FileAccessRecord r WHERE r.fileId = :fileId AND " +
           "r.accessTime >= :since ORDER BY r.accessTime DESC")
    List<FileAccessRecord> findRecentAccessRecords(@Param("fileId") String fileId, 
                                                   @Param("since") LocalDateTime since);
    
    /**
     * Count access records by IP address in time range
     */
    @Query("SELECT COUNT(r) FROM FileAccessRecord r WHERE r.accessIp = :ip AND " +
           "r.accessTime BETWEEN :startTime AND :endTime")
    long countByAccessIpAndTimeRange(@Param("ip") String ip,
                                    @Param("startTime") LocalDateTime startTime,
                                    @Param("endTime") LocalDateTime endTime);
    
    /**
     * Find suspicious access patterns (high frequency from same IP)
     */
    @Query("SELECT r.accessIp, COUNT(r) as accessCount FROM FileAccessRecord r " +
           "WHERE r.accessTime >= :since GROUP BY r.accessIp " +
           "HAVING COUNT(r) > :threshold ORDER BY COUNT(r) DESC")
    List<Object[]> findSuspiciousAccessPatterns(@Param("since") LocalDateTime since, 
                                               @Param("threshold") long threshold);
    
    /**
     * Get download statistics
     */
    @Query("SELECT COUNT(r) FROM FileAccessRecord r WHERE r.operation = 'DOWNLOAD' AND " +
           "r.accessTime BETWEEN :startTime AND :endTime")
    long getDownloadCount(@Param("startTime") LocalDateTime startTime, 
                         @Param("endTime") LocalDateTime endTime);
    
    /**
     * Delete old access records
     */
    void deleteByAccessTimeBefore(LocalDateTime cutoffTime);
}
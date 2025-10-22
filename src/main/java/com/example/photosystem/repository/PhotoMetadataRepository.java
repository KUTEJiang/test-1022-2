package com.example.photosystem.repository;

import com.example.photosystem.entity.PhotoMetadata;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Repository for PhotoMetadata entity
 */
@Repository
public interface PhotoMetadataRepository extends JpaRepository<PhotoMetadata, String> {
    
    /**
     * Find active photos by category
     */
    Page<PhotoMetadata> findByIsActiveTrueAndCategory(String category, Pageable pageable);
    
    /**
     * Find all active photos
     */
    Page<PhotoMetadata> findByIsActiveTrue(Pageable pageable);
    
    /**
     * Find photos by original name containing keyword
     */
    @Query("SELECT p FROM PhotoMetadata p WHERE p.isActive = true AND " +
           "LOWER(p.originalName) LIKE LOWER(CONCAT('%', :keyword, '%'))")
    Page<PhotoMetadata> findByOriginalNameContainingIgnoreCase(@Param("keyword") String keyword, Pageable pageable);
    
    /**
     * Find photos by uploader ID
     */
    Page<PhotoMetadata> findByIsActiveTrueAndUploaderId(String uploaderId, Pageable pageable);
    
    /**
     * Find photos by upload time range
     */
    @Query("SELECT p FROM PhotoMetadata p WHERE p.isActive = true AND " +
           "p.uploadTime BETWEEN :startTime AND :endTime")
    List<PhotoMetadata> findByUploadTimeBetween(@Param("startTime") LocalDateTime startTime,
                                                @Param("endTime") LocalDateTime endTime);
    
    /**
     * Find by checksum to detect duplicates
     */
    Optional<PhotoMetadata> findByChecksumAndIsActiveTrue(String checksum);
    
    /**
     * Find photos to cleanup (older than retention period)
     */
    @Query("SELECT p FROM PhotoMetadata p WHERE p.isActive = true AND " +
           "p.uploadTime < :cutoffTime")
    List<PhotoMetadata> findPhotosToCleanup(@Param("cutoffTime") LocalDateTime cutoffTime);
    
    /**
     * Count photos by category
     */
    long countByIsActiveTrueAndCategory(String category);
    
    /**
     * Calculate total file size for active photos
     */
    @Query("SELECT COALESCE(SUM(p.fileSize), 0) FROM PhotoMetadata p WHERE p.isActive = true")
    Long getTotalFileSize();
    
    /**
     * Find photos with missing thumbnail
     */
    @Query("SELECT p FROM PhotoMetadata p WHERE p.isActive = true AND p.thumbnailPath IS NULL")
    List<PhotoMetadata> findPhotosWithoutThumbnail();
}
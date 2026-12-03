package com.dheeraj.omnibusAIbackend.repository;

import com.dheeraj.omnibusAIbackend.entity.Analytics;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

@Transactional
public interface AnalyticsRepository extends JpaRepository<Analytics, Long> {
    // Fetches most recent logs for table
    List<Analytics> findTop10ByUserIdOrderByCreatedAtDesc(Long userId);

    // Fetches logs within a time range for charts
    List<Analytics> findByUserIdAndCreatedAtAfter(Long userId, LocalDateTime date);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Analytics a WHERE a.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
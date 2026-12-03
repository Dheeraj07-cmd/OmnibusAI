package com.dheeraj.omnibusAIbackend.repository;

import com.dheeraj.omnibusAIbackend.entity.Prompt;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

@Transactional
public interface PromptRepository extends JpaRepository<Prompt, Long> {
    List<Prompt> findByUserIdOrIsSystemTemplateTrueOrderByCreatedAtDesc(Long userId);
    boolean existsByIsSystemTemplateTrue();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Prompt a WHERE a.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
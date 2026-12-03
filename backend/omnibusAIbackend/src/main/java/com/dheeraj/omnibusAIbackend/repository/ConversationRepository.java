package com.dheeraj.omnibusAIbackend.repository;

import com.dheeraj.omnibusAIbackend.entity.Conversation;
import jakarta.transaction.Transactional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

@Transactional
public interface ConversationRepository extends JpaRepository<Conversation, Long> {
    List<Conversation> findByUserIdOrderByUpdatedAtDesc(Long userId);
    List<Conversation> findByFolderIdOrderByUpdatedAtDesc(Long folderId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Conversation a WHERE a.user.id = :userId")
    void deleteByUserId(@Param("userId") Long userId);
}
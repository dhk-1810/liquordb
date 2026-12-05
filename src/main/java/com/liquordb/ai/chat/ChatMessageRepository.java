package com.liquordb.ai.chat;

import com.liquordb.entity.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {

    List<ChatMessage> findTop100ByUserIdOrderByIdDesc(UUID userId);

    void deleteAllByUserId(UUID userId);
}

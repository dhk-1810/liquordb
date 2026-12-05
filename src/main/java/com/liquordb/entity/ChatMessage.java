package com.liquordb.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

import java.time.LocalDateTime;
import java.util.UUID;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Table(
        name = "chat_messages",
        indexes = @Index(name = "idx_chat_messages_user_id", columnList = "user_id, id")
)
public class ChatMessage {

    public enum Role {
        USER,
        ASSISTANT
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false, columnDefinition = "BINARY(16)")
    private UUID userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Role role;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @Column(name = "liquor_id")
    private Long liquorId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private ChatMessage(UUID userId, Role role, String content, Long liquorId) {
        this.userId = userId;
        this.role = role;
        this.content = content;
        this.liquorId = liquorId;
    }

    public static ChatMessage ofUser(UUID userId, String content, Long liquorId) {
        return new ChatMessage(userId, Role.USER, content, liquorId);
    }

    public static ChatMessage ofAssistant(UUID userId, String content, Long liquorId) {
        return new ChatMessage(userId, Role.ASSISTANT, content, liquorId);
    }
}

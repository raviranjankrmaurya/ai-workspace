package com.ratvic.direct;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "direct_messages")
public class DirectMessage {

    public enum SenderKind { USER, AI }

    @Id
    private UUID id;

    @Column(name = "thread_id", nullable = false)
    private UUID threadId;

    @Column(name = "sender_id")
    private UUID senderId;

    @Enumerated(EnumType.STRING)
    @Column(name = "sender_kind", nullable = false, length = 16)
    private SenderKind senderKind = SenderKind.USER;

    @Column(nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "file_id")
    private UUID fileId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected DirectMessage() {
    }

    public DirectMessage(UUID threadId, UUID senderId, SenderKind kind, String content, UUID fileId) {
        this.id = UUID.randomUUID();
        this.threadId = threadId;
        this.senderId = senderId;
        this.senderKind = kind;
        this.content = content;
        this.fileId = fileId;
    }

    public UUID getId() { return id; }
    public UUID getThreadId() { return threadId; }
    public UUID getSenderId() { return senderId; }
    public SenderKind getSenderKind() { return senderKind; }
    public String getContent() { return content; }
    public UUID getFileId() { return fileId; }
    public Instant getCreatedAt() { return createdAt; }
}

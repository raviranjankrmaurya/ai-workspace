package com.ratvic.projects;

import jakarta.persistence.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "project_documents")
public class ProjectDocument {

    @Id
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(name = "file_id", nullable = false)
    private UUID fileId;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected ProjectDocument() {
    }

    public ProjectDocument(UUID projectId, UUID fileId) {
        this.id = UUID.randomUUID();
        this.projectId = projectId;
        this.fileId = fileId;
    }

    public UUID getId() { return id; }
    public UUID getProjectId() { return projectId; }
    public UUID getFileId() { return fileId; }
    public Instant getCreatedAt() { return createdAt; }
}

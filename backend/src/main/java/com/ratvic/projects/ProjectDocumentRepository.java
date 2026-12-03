package com.ratvic.projects;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProjectDocumentRepository extends JpaRepository<ProjectDocument, UUID> {

    List<ProjectDocument> findByProjectId(UUID projectId);

    Optional<ProjectDocument> findByProjectIdAndFileId(UUID projectId, UUID fileId);

    void deleteByProjectIdAndFileId(UUID projectId, UUID fileId);
}

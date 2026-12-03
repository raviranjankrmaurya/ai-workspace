package com.ratvic.files;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UploadedFileRepository extends JpaRepository<UploadedFile, UUID> {

    Optional<UploadedFile> findByIdAndUserId(UUID id, UUID userId);

    List<UploadedFile> findByUserIdOrderByCreatedAtDesc(UUID userId);
}

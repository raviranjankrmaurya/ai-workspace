package com.ratvic.files;

import com.ratvic.artifacts.storage.StorageService;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;

/**
 * Chat attachments. Text-like files keep their content so the model can read them; other formats are
 * stored and downloadable but are never silently treated as text.
 */
@Service
public class FileService {

    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final int MAX_CONTEXT_CHARS = 12_000;

    private final UploadedFileRepository repository;
    private final StorageService storageService;

    public FileService(UploadedFileRepository repository, StorageService storageService) {
        this.repository = repository;
        this.storageService = storageService;
    }

    public record FileResponse(UUID id, String filename, String contentType, long sizeBytes,
                               boolean readable, String createdAt) {
        static FileResponse from(UploadedFile file) {
            return new FileResponse(file.getId(), file.getFilename(), file.getContentType(), file.getSizeBytes(),
                    file.getExtractedText() != null, file.getCreatedAt().toString());
        }
    }

    @Transactional
    public FileResponse upload(UUID userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Choose a file to upload.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Files are limited to 10 MB.");
        }
        String filename = file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename();
        String safeName = filename.replaceAll("[^A-Za-z0-9._-]", "_");
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new BadRequestException("Could not read that file.");
        }
        String storageKey = "uploads/" + userId + "/" + UUID.randomUUID() + "-" + safeName;
        storageService.put(storageKey, bytes);

        String contentType = file.getContentType() == null ? "application/octet-stream" : file.getContentType();
        UploadedFile entity = new UploadedFile(userId, filename, contentType, bytes.length, storageKey,
                extractText(safeName, contentType, bytes));
        repository.save(entity);
        return FileResponse.from(entity);
    }

    @Transactional(readOnly = true)
    public List<FileResponse> list(UUID userId) {
        return repository.findByUserIdOrderByCreatedAtDesc(userId).stream().map(FileResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public byte[] content(UUID userId, UUID fileId) {
        UploadedFile file = repository.findByIdAndUserId(fileId, userId)
                .orElseThrow(() -> new NotFoundException("File not found."));
        return storageService.get(file.getStorageKey());
    }

    /** Prompt block for the attachments of one request. */
    @Transactional(readOnly = true)
    public String contextFor(UUID userId, List<UUID> fileIds) {
        if (fileIds == null || fileIds.isEmpty()) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (UUID id : fileIds) {
            repository.findByIdAndUserId(id, userId).ifPresent(file -> {
                if (file.getExtractedText() == null || builder.length() > MAX_CONTEXT_CHARS) {
                    return;
                }
                String text = file.getExtractedText();
                int room = MAX_CONTEXT_CHARS - builder.length();
                builder.append("\n--- File: ").append(file.getFilename()).append(" ---\n")
                        .append(text.length() > room ? text.substring(0, Math.max(room, 0)) : text)
                        .append("\n");
            });
        }
        if (builder.isEmpty()) {
            return "";
        }
        return """

                The user attached these files. Ground your answer in them and say so when they do not cover
                the question.
                """ + builder;
    }

    private String extractText(String name, String contentType, byte[] bytes) {
        boolean textLike = contentType.startsWith("text/")
                || contentType.contains("json") || contentType.contains("xml") || contentType.contains("csv")
                || name.endsWith(".md") || name.endsWith(".txt") || name.endsWith(".java") || name.endsWith(".py")
                || name.endsWith(".js") || name.endsWith(".ts") || name.endsWith(".sql") || name.endsWith(".yml");
        if (!textLike) {
            return null;
        }
        String text = new String(bytes, StandardCharsets.UTF_8);
        return text.length() > MAX_CONTEXT_CHARS ? text.substring(0, MAX_CONTEXT_CHARS) : text;
    }
}

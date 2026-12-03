package com.ratvic.projects;

import com.ratvic.common.exception.NotFoundException;
import com.ratvic.files.FileService;
import com.ratvic.files.UploadedFile;
import com.ratvic.files.UploadedFileRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * A project is a named context. Its documents are read into the prompt for every conversation that
 * belongs to it, so switching models never loses the material.
 */
@Service
public class ProjectService {

    private static final int MAX_CONTEXT_CHARS = 20_000;

    private final ProjectRepository projectRepository;
    private final ProjectDocumentRepository documentRepository;
    private final UploadedFileRepository fileRepository;
    private final FileService fileService;

    public ProjectService(ProjectRepository projectRepository, ProjectDocumentRepository documentRepository,
                          UploadedFileRepository fileRepository, FileService fileService) {
        this.projectRepository = projectRepository;
        this.documentRepository = documentRepository;
        this.fileRepository = fileRepository;
        this.fileService = fileService;
    }

    public record ProjectResponse(UUID id, String name, String description, int documentCount,
                                  String updatedAt) {
    }

    public record ProjectDetail(UUID id, String name, String description, List<FileService.FileResponse> documents) {
    }

    @Transactional(readOnly = true)
    public List<ProjectResponse> list(UUID userId) {
        return projectRepository.findByUserIdOrderByUpdatedAtDesc(userId).stream()
                .map(project -> new ProjectResponse(project.getId(), project.getName(), project.getDescription(),
                        documentRepository.findByProjectId(project.getId()).size(),
                        project.getUpdatedAt().toString()))
                .toList();
    }

    @Transactional
    public ProjectResponse create(UUID userId, String name, String description) {
        Project project = new Project(userId, name.trim(), description == null ? null : description.trim());
        projectRepository.save(project);
        return new ProjectResponse(project.getId(), project.getName(), project.getDescription(), 0,
                project.getUpdatedAt().toString());
    }

    @Transactional(readOnly = true)
    public ProjectDetail detail(UUID userId, UUID projectId) {
        Project project = require(userId, projectId);
        List<FileService.FileResponse> documents = documentRepository.findByProjectId(projectId).stream()
                .map(link -> fileRepository.findById(link.getFileId()).orElse(null))
                .filter(java.util.Objects::nonNull)
                .map(file -> new FileService.FileResponse(file.getId(), file.getFilename(), file.getContentType(),
                        file.getSizeBytes(), file.getExtractedText() != null, file.getCreatedAt().toString()))
                .toList();
        return new ProjectDetail(project.getId(), project.getName(), project.getDescription(), documents);
    }

    @Transactional
    public ProjectDetail addDocument(UUID userId, UUID projectId, UUID fileId) {
        Project project = require(userId, projectId);
        fileRepository.findByIdAndUserId(fileId, userId)
                .orElseThrow(() -> new NotFoundException("File not found."));
        if (documentRepository.findByProjectIdAndFileId(projectId, fileId).isEmpty()) {
            documentRepository.save(new ProjectDocument(projectId, fileId));
        }
        project.touch();
        projectRepository.save(project);
        return detail(userId, projectId);
    }

    @Transactional
    public void removeDocument(UUID userId, UUID projectId, UUID fileId) {
        require(userId, projectId);
        documentRepository.deleteByProjectIdAndFileId(projectId, fileId);
    }

    @Transactional
    public void delete(UUID userId, UUID projectId) {
        projectRepository.delete(require(userId, projectId));
    }

    public Project require(UUID userId, UUID projectId) {
        return projectRepository.findByIdAndUserId(projectId, userId)
                .orElseThrow(() -> new NotFoundException("Project not found."));
    }

    /** Prompt block with every readable document in the project. */
    @Transactional(readOnly = true)
    public String contextFor(UUID userId, UUID projectId) {
        if (projectId == null) {
            return "";
        }
        Project project = projectRepository.findByIdAndUserId(projectId, userId).orElse(null);
        if (project == null) {
            return "";
        }
        StringBuilder builder = new StringBuilder();
        for (ProjectDocument link : documentRepository.findByProjectId(projectId)) {
            UploadedFile file = fileRepository.findById(link.getFileId()).orElse(null);
            if (file == null || file.getExtractedText() == null || builder.length() > MAX_CONTEXT_CHARS) {
                continue;
            }
            int room = MAX_CONTEXT_CHARS - builder.length();
            String text = file.getExtractedText();
            builder.append("\n--- Project document: ").append(file.getFilename()).append(" ---\n")
                    .append(text.length() > room ? text.substring(0, Math.max(room, 0)) : text).append("\n");
        }
        if (builder.isEmpty()) {
            return "";
        }
        return """

                This conversation belongs to the project "%s". Use its documents as background and say so when
                they do not cover the question.
                """.formatted(project.getName()) + builder;
    }
}

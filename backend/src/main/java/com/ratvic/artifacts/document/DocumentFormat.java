package com.ratvic.artifacts.document;

import com.ratvic.artifacts.ArtifactKind;

import java.util.Locale;

public enum DocumentFormat {
    PDF(ArtifactKind.PDF, "application/pdf", "pdf"),
    DOCX(ArtifactKind.DOCX, "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "docx"),
    PPTX(ArtifactKind.PPTX, "application/vnd.openxmlformats-officedocument.presentationml.presentation", "pptx"),
    HTML(ArtifactKind.HTML, "text/html; charset=utf-8", "html");

    private final ArtifactKind kind;
    private final String mimeType;
    private final String extension;

    DocumentFormat(ArtifactKind kind, String mimeType, String extension) {
        this.kind = kind;
        this.mimeType = mimeType;
        this.extension = extension;
    }

    public ArtifactKind kind() {
        return kind;
    }

    public String mimeType() {
        return mimeType;
    }

    public String extension() {
        return extension;
    }

    public static DocumentFormat parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return PDF;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "pdf" -> PDF;
            case "docx", "doc", "word" -> DOCX;
            case "pptx", "ppt", "slides", "powerpoint" -> PPTX;
            case "html", "htm" -> HTML;
            default -> throw new com.ratvic.common.exception.BadRequestException(
                    "Unsupported document format: " + raw + ". Use pdf, docx, pptx or html.");
        };
    }
}

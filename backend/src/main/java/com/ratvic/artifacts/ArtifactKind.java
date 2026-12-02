package com.ratvic.artifacts;

public enum ArtifactKind {
    PDF,
    DOCX,
    PPTX,
    HTML,
    IMAGE,
    VIDEO,
    OTHER;

    public boolean isInlineViewable() {
        return this == PDF || this == HTML || this == IMAGE || this == VIDEO;
    }
}

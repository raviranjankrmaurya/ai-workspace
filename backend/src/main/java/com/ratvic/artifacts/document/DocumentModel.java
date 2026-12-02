package com.ratvic.artifacts.document;

import java.util.List;

/** Provider-neutral document description rendered into PDF, DOCX, PPTX or HTML. */
public record DocumentModel(String title, String subtitle, List<Section> sections) {

    public record Section(String heading, List<String> paragraphs, List<String> bullets) {
    }
}

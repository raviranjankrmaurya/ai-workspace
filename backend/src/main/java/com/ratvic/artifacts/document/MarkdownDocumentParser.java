package com.ratvic.artifacts.document;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns an assistant answer (Markdown) into a document model: headings become sections, bullets stay
 * bullets, and prose becomes paragraphs. This is what makes "make this a PDF" a real operation rather
 * than a text dump.
 */
@Component
public class MarkdownDocumentParser {

    public DocumentModel parse(String title, String subtitle, String markdown) {
        List<DocumentModel.Section> sections = new ArrayList<>();
        String heading = null;
        List<String> paragraphs = new ArrayList<>();
        List<String> bullets = new ArrayList<>();

        for (String rawLine : markdown.split("\n")) {
            String line = rawLine.strip();
            if (line.startsWith("```")) {
                // Fenced code is kept as a paragraph rather than dropped.
                continue;
            }
            if (line.startsWith("#")) {
                flush(sections, heading, paragraphs, bullets);
                heading = line.replaceFirst("^#+\\s*", "");
                paragraphs = new ArrayList<>();
                bullets = new ArrayList<>();
                continue;
            }
            if (line.startsWith("- ") || line.startsWith("* ") || line.startsWith("• ")) {
                bullets.add(line.substring(2).strip());
                continue;
            }
            if (line.matches("^\\d+\\.\\s+.*")) {
                bullets.add(line.replaceFirst("^\\d+\\.\\s+", ""));
                continue;
            }
            if (line.isBlank()) {
                continue;
            }
            paragraphs.add(line);
        }
        flush(sections, heading, paragraphs, bullets);
        if (sections.isEmpty()) {
            sections.add(new DocumentModel.Section("Notes", List.of(markdown.isBlank() ? "No content." : markdown),
                    List.of()));
        }
        return new DocumentModel(title, subtitle, sections);
    }

    private void flush(List<DocumentModel.Section> sections, String heading, List<String> paragraphs,
                       List<String> bullets) {
        if (heading == null && paragraphs.isEmpty() && bullets.isEmpty()) {
            return;
        }
        sections.add(new DocumentModel.Section(heading == null ? null : heading.trim(),
                List.copyOf(paragraphs), List.copyOf(bullets)));
    }
}

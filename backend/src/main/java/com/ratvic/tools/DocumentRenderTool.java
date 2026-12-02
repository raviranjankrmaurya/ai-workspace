package com.ratvic.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ratvic.artifacts.Artifact;
import com.ratvic.artifacts.ArtifactService;
import com.ratvic.artifacts.document.DocumentFormat;
import com.ratvic.artifacts.document.DocumentModel;
import com.ratvic.artifacts.document.DocumentRenderService;
import com.ratvic.artifacts.document.RenderedDocument;
import com.ratvic.common.exception.BadRequestException;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Generates a real document (PDF, DOCX, PPTX or HTML) from a structured spec and stores it as an
 * artifact so the chat can open it in the viewer.
 */
@Component
public class DocumentRenderTool implements Tool {

    private static final int MAX_SECTIONS = 40;
    private static final int MAX_PARAGRAPHS = 40;

    private final DocumentRenderService renderService;
    private final ArtifactService artifactService;

    public DocumentRenderTool(DocumentRenderService renderService, ArtifactService artifactService) {
        this.renderService = renderService;
        this.artifactService = artifactService;
    }

    @Override
    public String name() {
        return "document_create";
    }

    @Override
    public String displayName() {
        return "Create document";
    }

    @Override
    public String description() {
        return "Create a PDF, Word, PowerPoint or HTML document from a title and sections, then return "
                + "a viewer link.";
    }

    @Override
    public ToolCategory category() {
        return ToolCategory.DOCUMENT;
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        properties.putObject("format").put("type", "string")
                .put("description", "pdf, docx, pptx or html");
        properties.putObject("title").put("type", "string");
        properties.putObject("subtitle").put("type", "string");
        ObjectNode sections = properties.putObject("sections");
        sections.put("type", "array");
        ObjectNode item = sections.putObject("items");
        item.put("type", "object");
        ObjectNode itemProps = item.putObject("properties");
        itemProps.putObject("heading").put("type", "string");
        itemProps.putObject("paragraphs").put("type", "array");
        itemProps.putObject("bullets").put("type", "array");
        schema.putArray("required").add("format").add("title");
        return schema;
    }

    @Override
    public ToolResult execute(ToolContext context, JsonNode input) {
        long startedAt = System.currentTimeMillis();
        DocumentFormat format = DocumentFormat.parse(input.hasNonNull("format") ? input.get("format").asText() : "pdf");
        String title = input.hasNonNull("title") ? input.get("title").asText() : "Untitled document";
        String subtitle = input.hasNonNull("subtitle") ? input.get("subtitle").asText() : null;

        List<DocumentModel.Section> sections = new ArrayList<>();
        JsonNode rawSections = input.path("sections");
        if (rawSections.isArray()) {
            int count = 0;
            for (JsonNode node : rawSections) {
                if (count++ >= MAX_SECTIONS) {
                    break;
                }
                sections.add(new DocumentModel.Section(
                        node.path("heading").asText(null),
                        strings(node.path("paragraphs"), MAX_PARAGRAPHS),
                        strings(node.path("bullets"), MAX_PARAGRAPHS)));
            }
        }
        if (sections.isEmpty() && !input.hasNonNull("sections")) {
            throw new BadRequestException("At least one section is required.");
        }

        RenderedDocument rendered = renderService.render(
                new DocumentModel(title, subtitle, sections), format);
        Artifact artifact = artifactService.create(context.userId(), context.conversationId(),
                context.messageId(), format, title, rendered.bytes(), rendered.previewHtml());

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("artifactId", artifact.getId().toString());
        data.put("kind", artifact.getKind().name());
        data.put("fileName", artifact.getFileName());
        data.put("mimeType", artifact.getMimeType());
        data.put("sizeBytes", artifact.getSizeBytes());
        data.put("contentUrl", artifactService.contentUrl(artifact));
        data.put("sections", sections.size());
        return ToolResult.ok(data, format.name() + " created (" + artifact.getSizeBytes() + " bytes)",
                System.currentTimeMillis() - startedAt);
    }

    private List<String> strings(JsonNode node, int limit) {
        if (!node.isArray()) {
            return List.of();
        }
        List<String> values = new ArrayList<>();
        for (JsonNode item : node) {
            if (values.size() >= limit) {
                break;
            }
            String text = item.asText("");
            if (!text.isBlank()) {
                values.add(text);
            }
        }
        return values;
    }
}

package com.ratvic.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ratvic.artifacts.Artifact;
import com.ratvic.artifacts.ArtifactService;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.net.UrlGuard;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Extracts text from a PDF, either from a public URL or from a stored artifact.
 * Enables "read this PDF" inside a chat turn.
 */
@Component
public class PdfExtractTool implements Tool {

    private static final int MAX_TEXT_CHARS = 20_000;
    private static final int MAX_BYTES = 20 * 1024 * 1024;

    private final ArtifactService artifactService;
    private final WebClient webClient;

    public PdfExtractTool(ArtifactService artifactService) {
        this.artifactService = artifactService;
        this.webClient = WebClient.builder()
                .codecs(codecs -> codecs.defaultCodecs().maxInMemorySize(MAX_BYTES))
                .build();
    }

    @Override
    public String name() {
        return "pdf_read";
    }

    @Override
    public String displayName() {
        return "Read PDF";
    }

    @Override
    public String description() {
        return "Extract text from a PDF by public URL or by Ratvic artifact id.";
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
        ObjectNode url = properties.putObject("url");
        url.put("type", "string");
        url.put("description", "Public URL of a PDF.");
        ObjectNode artifactId = properties.putObject("artifactId");
        artifactId.put("type", "string");
        artifactId.put("description", "Id of a PDF stored in this workspace.");
        schema.putArray("anyOf").add("url").add("artifactId");
        return schema;
    }

    @Override
    public ToolResult execute(ToolContext context, JsonNode input) {
        long startedAt = System.currentTimeMillis();
        byte[] bytes;
        String source;
        if (input.hasNonNull("artifactId")) {
            Artifact artifact = artifactService.requireOwned(context.userId(),
                    UUID.fromString(input.get("artifactId").asText()));
            bytes = artifactService.content(artifact);
            source = artifact.getFileName();
        } else {
            var uri = UrlGuard.requirePublicHttpUrl(input.hasNonNull("url") ? input.get("url").asText() : null);
            bytes = webClient.get().uri(uri).retrieve().bodyToMono(byte[].class)
                    .timeout(Duration.ofSeconds(30)).block();
            source = uri.toString();
        }
        if (bytes == null || bytes.length == 0) {
            throw new BadRequestException("The PDF could not be downloaded.");
        }

        try (PDDocument document = Loader.loadPDF(bytes)) {
            String text = new PDFTextStripper().getText(document);
            boolean truncated = text.length() > MAX_TEXT_CHARS;
            if (truncated) {
                text = text.substring(0, MAX_TEXT_CHARS) + "...";
            }
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("source", source);
            data.put("pages", document.getNumberOfPages());
            data.put("characters", text.length());
            data.put("truncated", truncated);
            data.put("text", text);
            return ToolResult.ok(data, "Extracted " + document.getNumberOfPages() + " pages from " + source,
                    System.currentTimeMillis() - startedAt);
        } catch (Exception ex) {
            throw new BadRequestException("That file is not a readable PDF.");
        }
    }

    static Mono<byte[]> unused() {
        return Mono.empty();
    }
}

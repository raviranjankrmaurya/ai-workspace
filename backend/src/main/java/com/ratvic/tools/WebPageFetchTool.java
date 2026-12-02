package com.ratvic.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.net.UrlGuard;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Fetches a public page and extracts a readable summary (title, description, lead image, text).
 * Used for the in-chat web viewer and as grounding context.
 */
@Component
public class WebPageFetchTool implements Tool {

    private static final int MAX_TEXT_CHARS = 8_000;

    @Override
    public String name() {
        return "web_page";
    }

    @Override
    public String displayName() {
        return "Read web page";
    }

    @Override
    public String description() {
        return "Fetch a public web page and return its title, description, lead image and readable text.";
    }

    @Override
    public ToolCategory category() {
        return ToolCategory.WEB;
    }

    @Override
    public JsonNode inputSchema() {
        ObjectNode schema = JsonNodeFactory.instance.objectNode();
        schema.put("type", "object");
        ObjectNode properties = schema.putObject("properties");
        ObjectNode url = properties.putObject("url");
        url.put("type", "string");
        url.put("description", "Public http(s) URL to read.");
        schema.putArray("required").add("url");
        return schema;
    }

    @Override
    public ToolResult execute(ToolContext context, JsonNode input) {
        long startedAt = System.currentTimeMillis();
        URI uri = UrlGuard.requirePublicHttpUrl(input.hasNonNull("url") ? input.get("url").asText() : null);
        Document document;
        try {
            document = Jsoup.connect(uri.toString())
                    .userAgent("Ratvic/1.0 (+https://ratvic.local)")
                    .timeout(15_000)
                    .followRedirects(true)
                    .maxBodySize(2 * 1024 * 1024)
                    .get();
        } catch (Exception ex) {
            throw new BadRequestException("The page could not be fetched: " + ex.getMessage());
        }

        Map<String, Object> data = extract(document, uri);
        String summary = data.get("title") + " — " + String.valueOf(data.get("description")).substring(0,
                Math.min(120, String.valueOf(data.get("description")).length()));
        return ToolResult.ok(data, summary, System.currentTimeMillis() - startedAt);
    }

    /** Pure extraction step, kept separate so it can be tested without network access. */
    Map<String, Object> extract(Document document, URI uri) {
        String text = document.body() == null ? "" : document.body().text();
        boolean truncated = text.length() > MAX_TEXT_CHARS;
        if (truncated) {
            text = text.substring(0, MAX_TEXT_CHARS) + "...";
        }
        String description = document.select("meta[name=description]").attr("content");
        String image = document.select("meta[property=og:image]").attr("content");
        String siteName = document.select("meta[property=og:site_name]").attr("content");
        String favicon = document.select("link[rel~=(?i)icon]").attr("abs:href");

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("url", uri.toString());
        data.put("title", document.title());
        data.put("description", description);
        data.put("image", image.isBlank() ? null : image);
        data.put("siteName", siteName.isBlank() ? uri.getHost() : siteName);
        data.put("faviconUrl", favicon.isBlank() ? null : favicon);
        data.put("text", text);
        data.put("truncated", truncated);
        data.put("characters", text.length());
        return data;
    }
}

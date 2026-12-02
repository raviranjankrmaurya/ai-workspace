package com.ratvic.tools;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ratvic.common.exception.BadRequestException;
import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WebPageFetchToolTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final WebPageFetchTool tool = new WebPageFetchTool();

    @Test
    void extractsTitleDescriptionImageAndText() {
        String html = """
                <html><head>
                  <title>Spring Boot 3.4 notes</title>
                  <meta name="description" content="Virtual threads and observability"/>
                  <meta property="og:image" content="https://cdn.example.com/og.png"/>
                  <meta property="og:site_name" content="Spring Blog"/>
                </head><body><p>Spring Boot 3.4 adds virtual threads.</p><p>More detail here.</p></body></html>
                """;

        Map<String, Object> data = tool.extract(Jsoup.parse(html), URI.create("https://spring.io/blog/3-4"));

        assertThat(data.get("title")).isEqualTo("Spring Boot 3.4 notes");
        assertThat(data.get("description")).isEqualTo("Virtual threads and observability");
        assertThat(data.get("image")).isEqualTo("https://cdn.example.com/og.png");
        assertThat(data.get("siteName")).isEqualTo("Spring Blog");
        assertThat(String.valueOf(data.get("text"))).contains("virtual threads");
    }

    @Test
    void truncatesVeryLongPages() {
        String html = "<html><body><p>" + "word ".repeat(4000) + "</p></body></html>";

        Map<String, Object> data = tool.extract(Jsoup.parse(html), URI.create("https://example.com"));

        assertThat((Boolean) data.get("truncated")).isTrue();
        assertThat(String.valueOf(data.get("text"))).endsWith("...");
    }

    @Test
    void refusesPrivateAddresses() {
        assertThatThrownBy(() -> tool.execute(ToolContext.of(UUID.randomUUID()),
                mapper.valueToTree(Map.of("url", "http://127.0.0.1:8080/actuator"))))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void requiresAUrl() {
        assertThatThrownBy(() -> tool.execute(ToolContext.of(UUID.randomUUID()), mapper.createObjectNode()))
                .isInstanceOf(BadRequestException.class);
    }
}

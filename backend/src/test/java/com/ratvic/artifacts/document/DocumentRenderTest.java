package com.ratvic.artifacts.document;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DocumentRenderTest {

    private final DocumentRenderService service = new DocumentRenderService(
            new HtmlDocumentRenderer(), new PdfDocumentRenderer(), new DocxDocumentRenderer(),
            new PptxDocumentRenderer());

    private DocumentModel model() {
        return new DocumentModel("Ratvic Quarterly Review", "Q3 summary", List.of(
                new DocumentModel.Section("Highlights", List.of("Streaming latency dropped to one second."),
                        List.of("Redis cache for model catalog", "Tool-per-file architecture")),
                new DocumentModel.Section("Next steps", List.of("Ship the viewer"), List.of())));
    }

    @Test
    void rendersAPdf() {
        RenderedDocument rendered = service.render(model(), DocumentFormat.PDF);

        assertThat(rendered.bytes()).isNotEmpty();
        assertThat(new String(rendered.bytes(), 0, 4, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF");
        assertThat(rendered.previewHtml()).contains("Ratvic Quarterly Review");
    }

    @Test
    void rendersADocx() {
        RenderedDocument rendered = service.render(model(), DocumentFormat.DOCX);
        // OOXML files are zip containers: "PK"
        assertThat(rendered.bytes()[0]).isEqualTo((byte) 'P');
        assertThat(rendered.bytes()[1]).isEqualTo((byte) 'K');
        assertThat(rendered.format().mimeType()).contains("wordprocessingml");
    }

    @Test
    void rendersAPptx() {
        RenderedDocument rendered = service.render(model(), DocumentFormat.PPTX);
        assertThat(rendered.bytes()[0]).isEqualTo((byte) 'P');
        assertThat(rendered.bytes()[1]).isEqualTo((byte) 'K');
        assertThat(rendered.format().extension()).isEqualTo("pptx");
    }

    @Test
    void rendersHtmlWithEscapedContent() {
        DocumentModel unsafe = new DocumentModel("Title <script>", null,
                List.of(new DocumentModel.Section("S", List.of("1 < 2 & 3 > 2"), List.of())));
        RenderedDocument rendered = service.render(unsafe, DocumentFormat.HTML);
        String html = new String(rendered.bytes(), StandardCharsets.UTF_8);

        assertThat(html).contains("Title &lt;script&gt;");
        assertThat(html).contains("1 &lt; 2 &amp; 3 &gt; 2");
        assertThat(html).doesNotContain("<script>");
    }
}

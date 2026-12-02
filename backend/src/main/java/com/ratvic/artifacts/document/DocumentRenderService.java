package com.ratvic.artifacts.document;

import org.springframework.stereotype.Service;

@Service
public class DocumentRenderService {

    private final HtmlDocumentRenderer htmlRenderer;
    private final PdfDocumentRenderer pdfRenderer;
    private final DocxDocumentRenderer docxRenderer;
    private final PptxDocumentRenderer pptxRenderer;

    public DocumentRenderService(HtmlDocumentRenderer htmlRenderer,
                                 PdfDocumentRenderer pdfRenderer,
                                 DocxDocumentRenderer docxRenderer,
                                 PptxDocumentRenderer pptxRenderer) {
        this.htmlRenderer = htmlRenderer;
        this.pdfRenderer = pdfRenderer;
        this.docxRenderer = docxRenderer;
        this.pptxRenderer = pptxRenderer;
    }

    /**
     * Renders the model in the requested format. An HTML preview is always produced so the UI can
     * show DOCX/PPTX content without a client-side Office renderer.
     */
    public RenderedDocument render(DocumentModel model, DocumentFormat format) {
        String preview = htmlRenderer.render(model);
        byte[] bytes = switch (format) {
            case PDF -> pdfRenderer.render(model);
            case DOCX -> docxRenderer.render(model);
            case PPTX -> pptxRenderer.render(model);
            case HTML -> preview.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        };
        return new RenderedDocument(bytes, format, preview);
    }
}

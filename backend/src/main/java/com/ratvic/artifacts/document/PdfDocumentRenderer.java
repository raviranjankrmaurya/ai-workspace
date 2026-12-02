package com.ratvic.artifacts.document;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Lays the document model out as an A4 PDF using the standard 14 fonts (no font embedding). */
@Component
public class PdfDocumentRenderer {

    private static final float MARGIN = 56f;
    private static final float PAGE_WIDTH = PDRectangle.A4.getWidth();
    private static final float PAGE_HEIGHT = PDRectangle.A4.getHeight();
    private static final float CONTENT_WIDTH = PAGE_WIDTH - (2 * MARGIN);
    private static final float BOTTOM_LIMIT = MARGIN + 48f;

    public byte[] render(DocumentModel model) {
        try (PDDocument document = new PDDocument()) {
            PDFont regular = new PDType1Font(Standard14Fonts.FontName.HELVETICA);
            PDFont bold = new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD);
            Cursor cursor = new Cursor(document, regular, bold);

            cursor.heading(model.title(), 22f, 26f);
            if (model.subtitle() != null && !model.subtitle().isBlank()) {
                cursor.paragraph(model.subtitle(), 11f, 16f, false);
            }
            cursor.space(10f);
            for (DocumentModel.Section section : model.sections()) {
                if (section.heading() != null && !section.heading().isBlank()) {
                    cursor.space(8f);
                    cursor.heading(section.heading(), 14f, 18f);
                }
                if (section.paragraphs() != null) {
                    for (String paragraph : section.paragraphs()) {
                        cursor.paragraph(paragraph, 10.5f, 15f, false);
                    }
                }
                if (section.bullets() != null) {
                    for (String bullet : section.bullets()) {
                        cursor.paragraph("\u2022  " + bullet, 10.5f, 15f, true);
                    }
                }
            }
            cursor.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            document.save(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not render the PDF document", ex);
        }
    }

    /** Minimal flowing-text cursor with automatic pagination. */
    private static final class Cursor {
        private final PDDocument document;
        private final PDFont regular;
        private final PDFont bold;
        private PDPage page;
        private PDPageContentStream stream;
        private float y;

        Cursor(PDDocument document, PDFont regular, PDFont bold) throws IOException {
            this.document = document;
            this.regular = regular;
            this.bold = bold;
            newPage();
        }

        private void newPage() throws IOException {
            if (stream != null) {
                stream.close();
            }
            page = new PDPage(PDRectangle.A4);
            document.addPage(page);
            stream = new PDPageContentStream(document, page);
            y = PAGE_HEIGHT - MARGIN;
        }

        void space(float amount) throws IOException {
            y -= amount;
            if (y < BOTTOM_LIMIT) {
                newPage();
            }
        }

        void heading(String text, float size, float lineHeight) throws IOException {
            for (String line : wrap(text, bold, size)) {
                if (y < BOTTOM_LIMIT) {
                    newPage();
                }
                stream.beginText();
                stream.setFont(bold, size);
                stream.newLineAtOffset(MARGIN, y);
                stream.showText(line);
                stream.endText();
                y -= lineHeight;
            }
        }

        void paragraph(String text, float size, float lineHeight, boolean indented) throws IOException {
            float x = indented ? MARGIN + 6f : MARGIN;
            float width = indented ? CONTENT_WIDTH - 6f : CONTENT_WIDTH;
            for (String line : wrap(text, regular, size, width)) {
                if (y < BOTTOM_LIMIT) {
                    newPage();
                }
                stream.beginText();
                stream.setFont(regular, size);
                stream.newLineAtOffset(x, y);
                stream.showText(line);
                stream.endText();
                y -= lineHeight;
            }
            y -= 3f;
        }

        void finish() throws IOException {
            if (stream != null) {
                stream.close();
                stream = null;
            }
        }

        private List<String> wrap(String text, PDFont font, float size) throws IOException {
            return wrap(text, font, size, CONTENT_WIDTH);
        }

        private List<String> wrap(String text, PDFont font, float size, float width) throws IOException {
            List<String> lines = new ArrayList<>();
            if (text == null || text.isBlank()) {
                return lines;
            }
            StringBuilder current = new StringBuilder();
            for (String word : text.replaceAll("\\s+", " ").trim().split(" ")) {
                String candidate = current.isEmpty() ? word : current + " " + word;
                if (widthOf(candidate, font, size) > width && !current.isEmpty()) {
                    lines.add(current.toString());
                    current = new StringBuilder(word);
                } else {
                    current = new StringBuilder(candidate);
                }
            }
            if (!current.isEmpty()) {
                lines.add(current.toString());
            }
            return lines;
        }

        private float widthOf(String text, PDFont font, float size) throws IOException {
            return font.getStringWidth(text) / 1000f * size;
        }
    }
}

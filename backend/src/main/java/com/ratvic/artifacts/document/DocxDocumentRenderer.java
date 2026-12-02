package com.ratvic.artifacts.document;

import org.apache.poi.xwpf.usermodel.ParagraphAlignment;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.poi.xwpf.usermodel.XWPFParagraph;
import org.apache.poi.xwpf.usermodel.XWPFRun;
import org.springframework.stereotype.Component;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Renders the document model to a Word (.docx) file. */
@Component
public class DocxDocumentRenderer {

    public byte[] render(DocumentModel model) {
        try (XWPFDocument document = new XWPFDocument(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            XWPFParagraph title = document.createParagraph();
            title.setAlignment(ParagraphAlignment.LEFT);
            XWPFRun titleRun = title.createRun();
            titleRun.setText(model.title());
            titleRun.setBold(true);
            titleRun.setFontSize(24);
            titleRun.addBreak();

            if (model.subtitle() != null && !model.subtitle().isBlank()) {
                XWPFRun subtitleRun = title.createRun();
                subtitleRun.setText(model.subtitle());
                subtitleRun.setFontSize(11);
                subtitleRun.setColor("45474D");
            }

            for (DocumentModel.Section section : model.sections()) {
                if (section.heading() != null && !section.heading().isBlank()) {
                    XWPFParagraph heading = document.createParagraph();
                    heading.setSpacingBefore(240);
                    XWPFRun headingRun = heading.createRun();
                    headingRun.setText(section.heading());
                    headingRun.setBold(true);
                    headingRun.setFontSize(15);
                }
                if (section.paragraphs() != null) {
                    for (String paragraph : section.paragraphs()) {
                        XWPFParagraph body = document.createParagraph();
                        body.createRun().setText(paragraph);
                    }
                }
                if (section.bullets() != null) {
                    for (String bullet : section.bullets()) {
                        XWPFParagraph item = document.createParagraph();
                        item.setIndentationLeft(360);
                        item.createRun().setText("\u2022  " + bullet);
                    }
                }
            }
            document.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not render the Word document", ex);
        }
    }
}

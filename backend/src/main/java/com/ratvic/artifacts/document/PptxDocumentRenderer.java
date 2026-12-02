package com.ratvic.artifacts.document;

import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xslf.usermodel.XSLFSlide;
import org.apache.poi.xslf.usermodel.XSLFTextBox;
import org.apache.poi.xslf.usermodel.XSLFTextParagraph;
import org.apache.poi.xslf.usermodel.XSLFTextRun;
import org.springframework.stereotype.Component;

import java.awt.Rectangle;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

/** Renders the document model to a PowerPoint (.pptx) deck: one title slide, one slide per section. */
@Component
public class PptxDocumentRenderer {

    private static final int WIDTH = 960;
    private static final int HEIGHT = 540;

    public byte[] render(DocumentModel model) {
        try (XMLSlideShow deck = new XMLSlideShow(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            deck.setPageSize(new java.awt.Dimension(WIDTH, HEIGHT));

            XSLFSlide titleSlide = deck.createSlide();
            XSLFTextBox titleBox = titleSlide.createTextBox();
            titleBox.setAnchor(new Rectangle(60, 180, WIDTH - 120, 160));
            XSLFTextParagraph titleParagraph = titleBox.addNewTextParagraph();
            XSLFTextRun titleRun = titleParagraph.addNewTextRun();
            titleRun.setText(model.title());
            titleRun.setFontSize(34.0);
            titleRun.setBold(true);
            if (model.subtitle() != null && !model.subtitle().isBlank()) {
                XSLFTextParagraph subtitleParagraph = titleBox.addNewTextParagraph();
                subtitleParagraph.addNewTextRun().setText(model.subtitle());
            }

            for (DocumentModel.Section section : model.sections()) {
                XSLFSlide slide = deck.createSlide();
                XSLFTextBox heading = slide.createTextBox();
                heading.setAnchor(new Rectangle(60, 40, WIDTH - 120, 80));
                XSLFTextRun headingRun = heading.addNewTextParagraph().addNewTextRun();
                headingRun.setText(section.heading() == null ? "Details" : section.heading());
                headingRun.setFontSize(26.0);
                headingRun.setBold(true);

                XSLFTextBox body = slide.createTextBox();
                body.setAnchor(new Rectangle(60, 140, WIDTH - 120, HEIGHT - 200));
                if (section.paragraphs() != null) {
                    for (String paragraph : section.paragraphs()) {
                        XSLFTextParagraph textParagraph = body.addNewTextParagraph();
                        textParagraph.addNewTextRun().setText(paragraph);
                    }
                }
                if (section.bullets() != null) {
                    for (String bullet : section.bullets()) {
                        XSLFTextParagraph textParagraph = body.addNewTextParagraph();
                        textParagraph.addNewTextRun().setText("\u2022  " + bullet);
                    }
                }
            }
            deck.write(out);
            return out.toByteArray();
        } catch (IOException ex) {
            throw new IllegalStateException("Could not render the PowerPoint deck", ex);
        }
    }
}

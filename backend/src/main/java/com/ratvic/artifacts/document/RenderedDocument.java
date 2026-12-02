package com.ratvic.artifacts.document;

public record RenderedDocument(byte[] bytes, DocumentFormat format, String previewHtml) {
}

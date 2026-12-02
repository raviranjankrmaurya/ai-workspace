package com.ratvic.artifacts;

import com.ratvic.artifacts.document.DocumentFormat;
import com.ratvic.artifacts.document.DocumentModel;
import com.ratvic.artifacts.document.DocumentRenderService;
import com.ratvic.artifacts.document.MarkdownDocumentParser;
import com.ratvic.artifacts.document.RenderedDocument;
import com.ratvic.artifacts.dto.ArtifactResponse;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.conversation.Conversation;
import com.ratvic.conversation.ConversationService;
import com.ratvic.conversation.ConversationType;
import com.ratvic.message.Message;
import com.ratvic.message.MessageRepository;
import com.ratvic.message.MessageRole;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/** "Turn this conversation into a document": parses the latest answer and stores a real file. */
@Service
public class ConversationExportService {

    private final ConversationService conversationService;
    private final MessageRepository messageRepository;
    private final MarkdownDocumentParser parser;
    private final DocumentRenderService renderService;
    private final ArtifactService artifactService;

    public ConversationExportService(ConversationService conversationService,
                                     MessageRepository messageRepository,
                                     MarkdownDocumentParser parser,
                                     DocumentRenderService renderService,
                                     ArtifactService artifactService) {
        this.conversationService = conversationService;
        this.messageRepository = messageRepository;
        this.parser = parser;
        this.renderService = renderService;
        this.artifactService = artifactService;
    }

    @Transactional
    public ArtifactResponse export(UUID userId, UUID conversationId, DocumentFormat format, String titleOverride) {
        Conversation conversation = conversationService.requireOwned(userId, conversationId);
        List<Message> messages = messageRepository.findByConversationIdOrderByCreatedAtAscIdAsc(conversationId);
        Message answer = messages.stream()
                .filter(message -> message.getRole() == MessageRole.ASSISTANT)
                .filter(message -> message.getContent() != null && !message.getContent().isBlank())
                .reduce((first, second) -> second)
                .orElseThrow(() -> new BadRequestException(
                        "There is no answer to export yet. Send a message first."));

        String title = titleOverride == null || titleOverride.isBlank() ? conversation.getTitle() : titleOverride;
        String subtitle = "Exported from Ratvic on " + Instant.now().atZone(ZoneOffset.UTC)
                .format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm 'UTC'"));
        DocumentModel model = parser.parse(title, subtitle, answer.getContent());
        RenderedDocument rendered = renderService.render(model, format);
        Artifact artifact = artifactService.create(userId, conversationId, answer.getId(), format, title,
                rendered.bytes(), rendered.previewHtml());
        return artifactService.toResponse(artifact);
    }
}

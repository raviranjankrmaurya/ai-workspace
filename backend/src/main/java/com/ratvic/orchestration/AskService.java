package com.ratvic.orchestration;

import com.ratvic.common.exception.BadRequestException;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.UUID;

/** Entry point for the merged search + chat surface. */
@Service
public class AskService {

    private final ChatService chatService;

    public AskService(ChatService chatService) {
        this.chatService = chatService;
    }

    public SseEmitter stream(UUID userId, AskRequest request) {
        boolean grounded = request.searchMode();
        PreparedChat prepared;
        if (request.incognitoEnabled()) {
            prepared = chatService.prepareEphemeral(userId, request.content(), request.modelKey(), grounded,
                    request.attachmentIds());
        } else if (request.conversationId() != null && !request.conversationId().isBlank()) {
            prepared = chatService.prepare(userId, parseConversationId(request.conversationId()),
                    request.content(), request.modelKey(), grounded);
        } else {
            prepared = chatService.prepareNew(userId, request.content(), request.modelKey(), grounded,
                    request.attachmentIds(), null);
        }
        return chatService.stream(prepared);
    }

    private UUID parseConversationId(String raw) {
        try {
            return UUID.fromString(raw);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("That conversation id is not valid.");
        }
    }
}

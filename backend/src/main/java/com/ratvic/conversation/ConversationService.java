package com.ratvic.conversation;

import com.ratvic.common.api.PageResult;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.NotFoundException;
import com.ratvic.conversation.dto.ConversationSummary;
import com.ratvic.conversation.dto.CreateConversationRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.UUID;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;

    public ConversationService(ConversationRepository conversationRepository) {
        this.conversationRepository = conversationRepository;
    }

    @Transactional
    public Conversation create(UUID userId, ConversationType type, String title, String modelKey) {
        String safeTitle = title == null || title.isBlank() ? defaultTitle(type) : truncate(title.trim(), 300);
        Conversation conversation = new Conversation(userId, type, safeTitle, modelKey);
        return conversationRepository.save(conversation);
    }

    @Transactional(readOnly = true)
    public Conversation requireOwned(UUID userId, UUID conversationId) {
        return conversationRepository.findByIdAndUserId(conversationId, userId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));
    }

    @Transactional(readOnly = true)
    public Conversation requireOwned(UUID userId, UUID conversationId, ConversationType expectedType) {
        Conversation conversation = requireOwned(userId, conversationId);
        if (conversation.getType() != expectedType) {
            throw new BadRequestException("Conversation " + conversationId
                    + " is a " + conversation.getType() + " conversation, not " + expectedType + ".");
        }
        return conversation;
    }

    @Transactional(readOnly = true)
    public PageResult<ConversationSummary> list(UUID userId, ConversationType type, String query, int page, int size) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), clampSize(size), Sort.by(Sort.Direction.DESC, "updatedAt"));
        Page<Conversation> result = (query == null || query.isBlank())
                ? conversationRepository.findActive(userId, type, pageable)
                : conversationRepository.search(userId, type, query.trim(), pageable);
        return PageResult.of(result, ConversationSummary::from);
    }

    /** Rename, pin or archive in one call; null fields are left untouched. */
    @Transactional
    public ConversationSummary update(UUID userId, UUID conversationId, String title, Boolean pinned,
                                      Boolean archived, ConversationType expectedType) {
        Conversation conversation = expectedType == null
                ? requireOwned(userId, conversationId)
                : requireOwned(userId, conversationId, expectedType);
        if (title != null && !title.isBlank()) {
            conversation.rename(title);
        }
        if (pinned != null) {
            conversation.setPinned(pinned);
        }
        if (archived != null) {
            conversation.setArchived(archived);
        }
        conversationRepository.save(conversation);
        return ConversationSummary.from(conversation);
    }

    @Transactional
    public ConversationSummary rename(UUID userId, UUID conversationId, String title, ConversationType expectedType) {
        Conversation conversation = expectedType == null
                ? requireOwned(userId, conversationId)
                : requireOwned(userId, conversationId, expectedType);
        conversation.setTitle(truncate(title.trim(), 300));
        conversationRepository.save(conversation);
        return ConversationSummary.from(conversation);
    }

    @Transactional
    public void delete(UUID userId, UUID conversationId, ConversationType expectedType) {
        Conversation conversation = expectedType == null
                ? requireOwned(userId, conversationId)
                : requireOwned(userId, conversationId, expectedType);
        conversationRepository.delete(conversation);
    }

    @Transactional
    public void touch(Conversation conversation) {
        conversation.touch();
        conversationRepository.save(conversation);
    }

    @Transactional
    public Conversation createFromRequest(UUID userId, CreateConversationRequest request, ConversationType forcedType) {
        ConversationType type = forcedType;
        if (type == null) {
            type = request.type() == null ? ConversationType.AI_CHAT : parseType(request.type());
        }
        return create(userId, type, request.title(), request.modelKey());
    }

    public static ConversationType parseType(String raw) {
        if (raw == null || raw.isBlank()) {
            return ConversationType.AI_CHAT;
        }
        try {
            return ConversationType.valueOf(raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unknown conversation type: " + raw);
        }
    }

    private String defaultTitle(ConversationType type) {
        return type == ConversationType.AI_SEARCH ? "New search" : "New chat";
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static int clampSize(int size) {
        if (size <= 0) {
            return 20;
        }
        return Math.min(size, 100);
    }
}

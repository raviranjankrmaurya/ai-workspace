package com.ratvic.search;

import com.ratvic.common.exception.NotFoundException;
import com.ratvic.conversation.Conversation;
import com.ratvic.conversation.ConversationService;
import com.ratvic.conversation.ConversationType;
import com.ratvic.conversation.dto.ConversationSummary;
import com.ratvic.message.Message;
import com.ratvic.message.MessageRole;
import com.ratvic.message.MessageService;
import com.ratvic.message.MessageStatus;
import com.ratvic.message.dto.MessageResponse;
import com.ratvic.search.dto.SearchDetailResponse;
import com.ratvic.search.dto.SearchHistoryItem;
import com.ratvic.search.dto.SourceResponse;
import com.ratvic.search.provider.SearchResultItem;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class SearchSessionService {

    private final SearchSessionRepository sessionRepository;
    private final SearchResultRepository resultRepository;
    private final ConversationService conversationService;
    private final MessageService messageService;
    private final ObjectMapper objectMapper;

    public SearchSessionService(SearchSessionRepository sessionRepository,
                                SearchResultRepository resultRepository,
                                ConversationService conversationService,
                                MessageService messageService,
                                ObjectMapper objectMapper) {
        this.sessionRepository = sessionRepository;
        this.resultRepository = resultRepository;
        this.conversationService = conversationService;
        this.messageService = messageService;
        this.objectMapper = objectMapper;
    }

    public record Started(SearchSession session, Conversation conversation, Message userMessage,
                          List<SearchResult> results) {
    }

    @Transactional
    public Started start(UUID userId, String query, String searchProviderKey, String modelKey,
                         List<SearchResultItem> items, List<String> relatedQuestions, long latencyMs) {
        Conversation conversation = conversationService.create(userId, ConversationType.AI_SEARCH, query, modelKey);
        Message userMessage = messageService.append(conversation, MessageRole.USER, query, modelKey,
                MessageStatus.COMPLETE);
        return persist(conversation, null, userId, query, searchProviderKey, items, relatedQuestions, latencyMs,
                userMessage);
    }

    /** Grounded chat: sources are attached to an existing chat conversation and message. */
    @Transactional
    public Started startForMessage(UUID userId, UUID conversationId, UUID messageId, String query,
                                   String searchProviderKey, List<SearchResultItem> items,
                                   List<String> relatedQuestions, long latencyMs) {
        Conversation conversation = conversationService.requireOwned(userId, conversationId,
                ConversationType.AI_CHAT);
        return persist(conversation, messageId, userId, query, searchProviderKey, items, relatedQuestions,
                latencyMs, null);
    }

    private Started persist(Conversation conversation, UUID messageId, UUID userId, String query,
                            String searchProviderKey, List<SearchResultItem> items,
                            List<String> relatedQuestions, long latencyMs, Message userMessage) {
        String relatedJson = toJson(relatedQuestions);
        SearchSession session = sessionRepository.save(new SearchSession(
                conversation.getId(), messageId, userId, query, searchProviderKey, items.size(), latencyMs,
                relatedJson));
        List<SearchResult> results = new ArrayList<>();
        int position = 1;
        for (SearchResultItem item : items) {
            results.add(resultRepository.save(new SearchResult(
                    session, position++, item.title(), item.url(), domainOf(item.url()), item.snippet(),
                    item.publishedAt(), faviconOf(item.url()), item.score(), item.thumbnailUrl(),
                    item.mediaUrl())));
        }
        return new Started(session, conversation, userMessage, results);
    }

    @Transactional
    public void markCompleted(UUID sessionId) {
        sessionRepository.findById(sessionId).ifPresent(SearchSession::complete);
    }

    @Transactional
    public void markFailed(UUID sessionId) {
        sessionRepository.findById(sessionId).ifPresent(SearchSession::fail);
    }

    @Transactional(readOnly = true)
    public SearchSession requireSession(UUID userId, UUID conversationId) {
        SearchSession session = sessionRepository.findFirstByConversationIdOrderByCreatedAtDesc(conversationId)
                .orElseThrow(() -> new NotFoundException("Search session not found."));
        if (!session.getUserId().equals(userId)) {
            throw new NotFoundException("Search session not found.");
        }
        return session;
    }

    @Transactional(readOnly = true)
    public List<SearchHistoryItem> history(UUID userId, List<ConversationSummary> conversations) {
        List<SearchHistoryItem> items = new ArrayList<>();
        for (ConversationSummary summary : conversations) {
            SearchSession session = sessionRepository.findFirstByConversationIdOrderByCreatedAtDesc(summary.id()).orElse(null);
            items.add(new SearchHistoryItem(
                    summary.id(),
                    summary.title(),
                    session == null ? summary.title() : session.getQuery(),
                    session == null ? null : session.getProvider(),
                    session == null ? null : session.getStatus().name(),
                    session == null ? 0 : session.getResultCount(),
                    summary.createdAt(),
                    summary.updatedAt()));
        }
        return items;
    }

    @Transactional(readOnly = true)
    public List<SearchResult> sessionResults(UUID sessionId) {
        return resultRepository.findBySessionIdOrderByPositionAsc(sessionId);
    }

    @Transactional(readOnly = true)
    public List<SourceResponse> sources(UUID userId, UUID conversationId) {
        SearchSession session = requireSession(userId, conversationId);
        return resultRepository.findBySessionIdOrderByPositionAsc(session.getId()).stream()
                .map(SourceResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public SearchDetailResponse detail(UUID userId, UUID conversationId, List<MessageResponse> messages,
                                       List<com.ratvic.citations.dto.CitationResponse> citations) {
        Conversation conversation = conversationService.requireOwned(userId, conversationId,
                ConversationType.AI_SEARCH);
        SearchSession session = requireSession(userId, conversationId);
        return new SearchDetailResponse(
                ConversationSummary.from(conversation),
                session.getQuery(),
                session.getProvider(),
                session.getStatus().name(),
                session.getLatencyMs(),
                fromJson(session.getRelatedQuestions()),
                messages,
                resultRepository.findBySessionIdOrderByPositionAsc(session.getId()).stream()
                        .map(SourceResponse::from).toList(),
                citations);
    }

    private String toJson(List<String> values) {
        try {
            return objectMapper.writeValueAsString(values == null ? List.of() : values);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private List<String> fromJson(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<String>>() {
            });
        } catch (Exception ex) {
            return List.of();
        }
    }

    static String domainOf(String url) {
        try {
            String host = java.net.URI.create(url).getHost();
            if (host == null) {
                return "";
            }
            return host.startsWith("www.") ? host.substring(4) : host;
        } catch (RuntimeException ex) {
            return "";
        }
    }

    static String faviconOf(String url) {
        String domain = domainOf(url);
        return domain.isBlank() ? null : "https://www.google.com/s2/favicons?domain=" + domain + "&sz=64";
    }
}

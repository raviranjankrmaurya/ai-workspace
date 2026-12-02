package com.ratvic.search;

import com.ratvic.citations.CitationService;
import com.ratvic.citations.dto.CitationResponse;
import com.ratvic.common.exception.ProviderException;
import com.ratvic.common.stream.SseEmitterSupport;
import com.ratvic.config.SearchProperties;
import com.ratvic.message.MessageService;
import com.ratvic.model.ModelCatalogService;
import com.ratvic.model.ModelConfiguration;
import com.ratvic.model.dto.ModelResponse;
import com.ratvic.orchestration.AutoModelSelector;
import com.ratvic.provider.AiProvider;
import com.ratvic.provider.ChatCompletionRequest;
import com.ratvic.provider.ChatMessage;
import com.ratvic.provider.ProviderChunk;
import com.ratvic.provider.ProviderRegistry;
import com.ratvic.provider.ProviderResolver;
import com.ratvic.provider.ProviderResult;
import com.ratvic.search.dto.SearchAnswerResponse;
import com.ratvic.search.dto.SearchRequest;
import com.ratvic.search.dto.SourceResponse;
import com.ratvic.search.provider.SearchProvider;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.search.provider.SearchProviderResult;
import com.ratvic.search.provider.SearchQuery;
import com.ratvic.search.provider.SearchResultItem;
import com.ratvic.tools.ToolExecution;
import com.ratvic.tools.ToolExecutionService;
import com.ratvic.user.UserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class SearchService {

    private static final Logger log = LoggerFactory.getLogger(SearchService.class);
    private static final long SSE_TIMEOUT_MS = 300_000L;
    private static final int MAX_URL_LENGTH = 2000;

    private static final String SYSTEM_PROMPT = """
            You are Ratvic Search. Answer the user's question using ONLY the numbered web sources provided.
            Cite every claim that comes from a source with its number in square brackets, for example [1] or [2][3].
            Never invent sources, URLs or facts. If the sources do not answer the question, say what is missing.
            Prefer a short direct answer followed by supporting detail, using Markdown.
            """;

    private final SearchProviderRegistry searchProviderRegistry;
    private final SearchSessionService searchSessionService;
    private final CitationService citationService;
    private final ModelCatalogService modelCatalogService;
    private final ProviderRegistry providerRegistry;
    private final ProviderResolver providerResolver;
    private final AutoModelSelector autoModelSelector;
    private final UserService userService;
    private final MessageService messageService;
    private final ToolExecutionService toolExecutionService;
    private final SearchProperties searchProperties;
    private final ObjectMapper objectMapper;
    private final Executor streamingExecutor;

    public SearchService(SearchProviderRegistry searchProviderRegistry,
                         SearchSessionService searchSessionService,
                         CitationService citationService,
                         ModelCatalogService modelCatalogService,
                         ProviderRegistry providerRegistry,
                         ProviderResolver providerResolver,
                         AutoModelSelector autoModelSelector,
                         UserService userService,
                         MessageService messageService,
                         ToolExecutionService toolExecutionService,
                         SearchProperties searchProperties,
                         ObjectMapper objectMapper,
                         @Qualifier("streamingExecutor") Executor streamingExecutor) {
        this.searchProviderRegistry = searchProviderRegistry;
        this.searchSessionService = searchSessionService;
        this.citationService = citationService;
        this.modelCatalogService = modelCatalogService;
        this.providerRegistry = providerRegistry;
        this.providerResolver = providerResolver;
        this.autoModelSelector = autoModelSelector;
        this.userService = userService;
        this.messageService = messageService;
        this.toolExecutionService = toolExecutionService;
        this.searchProperties = searchProperties;
        this.objectMapper = objectMapper;
        this.streamingExecutor = streamingExecutor;
    }

    public SearchPrepared prepare(UUID userId, SearchRequest request) {
        String query = request.query().trim();
        SearchProvider searchProvider = searchProviderRegistry.requireProvider();
        int maxResults = request.maxResults() == null
                ? searchProperties.maxResults()
                : Math.min(request.maxResults(), searchProperties.maxResults());

        long startedAt = System.currentTimeMillis();
        SearchProviderResult providerResult;
        try {
            providerResult = searchProvider.search(new SearchQuery(query, maxResults))
                    .block(Duration.ofSeconds(30));
        } catch (RuntimeException ex) {
            log.warn("Search provider {} failed: {}", searchProvider.key(), ex.getMessage());
            throw new ProviderException("The search provider failed: " + safeMessage(ex));
        }
        long latency = System.currentTimeMillis() - startedAt;
        if (providerResult == null) {
            throw new ProviderException("The search provider returned no response.");
        }

        List<SearchResultItem> items = normalize(providerResult.items(), maxResults);
        String modelKey = resolveModelKey(userId, query, request.modelKey());
        ModelConfiguration model = modelCatalogService.requireModel(modelKey, userId);

        SearchSessionService.Started started = searchSessionService.start(
                userId, query, searchProvider.key(), modelKey, items, providerResult.relatedQuestions(), latency);

        ToolExecution execution = toolExecutionService.start(started.conversation().getId(), "web_search",
                truncate(query, 500));
        if (items.isEmpty()) {
            toolExecutionService.fail(execution, "No results returned by " + searchProvider.displayName(), latency);
        } else {
            toolExecutionService.succeed(execution, items.size() + " results from "
                    + searchProvider.displayName(), latency);
        }

        var assistant = messageService.append(started.conversation(), com.ratvic.message.MessageRole.ASSISTANT,
                "", modelKey, com.ratvic.message.MessageStatus.STREAMING);

        ChatCompletionRequest completionRequest = new ChatCompletionRequest(
                model.getModelKey(),
                SYSTEM_PROMPT,
                List.of(ChatMessage.user(buildPrompt(query, items))),
                0.3,
                Math.min(searchProperties.answerMaxTokens(), model.getMaxOutputTokens()));

        List<SourceResponse> sources = started.results().stream().map(SourceResponse::from).toList();
        return new SearchPrepared(
                started.conversation().getId(),
                started.session().getId(),
                assistant.getId(),
                query,
                modelKey,
                model.getProvider().getKey(),
                searchProvider.key(),
                completionRequest,
                sources,
                providerResult.relatedQuestions() == null ? List.of() : providerResult.relatedQuestions(),
                userId);
    }

    public SseEmitter stream(SearchPrepared prepared) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicReference<Disposable> subscription = new AtomicReference<>();
        emitter.onTimeout(() -> dispose(subscription));
        emitter.onError(error -> dispose(subscription));
        emitter.onCompletion(() -> dispose(subscription));
        streamingExecutor.execute(() -> runStream(prepared, emitter, subscription));
        return emitter;
    }

    public SearchAnswerResponse searchSync(UUID userId, SearchRequest request) {
        SearchPrepared prepared = prepare(userId, request);
        AiProvider provider = providerResolver.forUser(prepared.userId(), prepared.providerKey());
        String answer;
        Integer inputTokens = null;
        Integer outputTokens = null;
        String finishReason = "stop";
        try {
            ProviderResult result = provider.complete(prepared.request()).block(Duration.ofSeconds(120));
            if (result == null) {
                throw new ProviderException("The model returned no response.");
            }
            answer = result.text();
            inputTokens = result.inputTokens();
            outputTokens = result.outputTokens();
            finishReason = result.finishReason() == null ? "stop" : result.finishReason();
        } catch (RuntimeException ex) {
            messageService.fail(prepared.assistantMessageId(), "", safeMessage(ex));
            searchSessionService.markFailed(prepared.sessionId());
            throw ex instanceof com.ratvic.common.exception.ApiException apiException
                    ? apiException
                    : new ProviderException("The answer could not be generated.");
        }
        messageService.complete(prepared.assistantMessageId(), answer, inputTokens, outputTokens, finishReason);
        List<com.ratvic.search.SearchResult> results = resultsFor(prepared.sessionId());
        List<CitationResponse> citations = citationService.persist(prepared.assistantMessageId(), answer, results);
        searchSessionService.markCompleted(prepared.sessionId());
        return new SearchAnswerResponse(
                prepared.conversationId(),
                prepared.sessionId(),
                prepared.assistantMessageId(),
                prepared.query(),
                answer,
                prepared.modelKey(),
                prepared.searchProviderKey(),
                prepared.sources(),
                citations,
                prepared.relatedQuestions(),
                Instant.now());
    }

    private void runStream(SearchPrepared prepared, SseEmitter emitter, AtomicReference<Disposable> subscription) {
        StringBuilder buffer = new StringBuilder();
        int[] usage = new int[]{0, 0};
        String[] finishReason = new String[]{"stop"};

        Map<String, Object> start = new LinkedHashMap<>();
        start.put("conversationId", prepared.conversationId());
        start.put("sessionId", prepared.sessionId());
        start.put("messageId", prepared.assistantMessageId());
        start.put("query", prepared.query());
        start.put("model", prepared.modelKey());
        start.put("provider", prepared.searchProviderKey());
        start.put("sources", prepared.sources());
        start.put("relatedQuestions", prepared.relatedQuestions());
        if (!SseEmitterSupport.send(emitter, objectMapper, "search_start", start)) {
            messageService.fail(prepared.assistantMessageId(), "", "Client disconnected before streaming started.");
            searchSessionService.markFailed(prepared.sessionId());
            SseEmitterSupport.complete(emitter);
            return;
        }

        AiProvider provider;
        try {
            provider = providerResolver.forUser(prepared.userId(), prepared.providerKey());
        } catch (RuntimeException ex) {
            messageService.fail(prepared.assistantMessageId(), "", safeMessage(ex));
            searchSessionService.markFailed(prepared.sessionId());
            SseEmitterSupport.send(emitter, objectMapper, "error",
                    Map.of("code", "PROVIDER_NOT_CONFIGURED", "message", safeMessage(ex)));
            SseEmitterSupport.complete(emitter);
            return;
        }

        Disposable disposable = provider.stream(prepared.request()).subscribe(
                chunk -> handleChunk(chunk, buffer, usage, finishReason, emitter, subscription),
                error -> {
                    log.warn("Search answer stream failed for session {}: {}", prepared.sessionId(),
                            error.getMessage());
                    messageService.fail(prepared.assistantMessageId(), buffer.toString(), safeMessage(error));
                    searchSessionService.markFailed(prepared.sessionId());
                    SseEmitterSupport.send(emitter, objectMapper, "error",
                            Map.of("code", "PROVIDER_ERROR", "message", safeMessage(error)));
                    SseEmitterSupport.complete(emitter);
                },
                () -> {
                    String answer = buffer.toString();
                    messageService.complete(prepared.assistantMessageId(), answer,
                            usage[0] == 0 ? null : usage[0],
                            usage[1] == 0 ? null : usage[1], finishReason[0]);
                    List<CitationResponse> citations = citationService.persist(
                            prepared.assistantMessageId(), answer, resultsFor(prepared.sessionId()));
                    searchSessionService.markCompleted(prepared.sessionId());
                    Map<String, Object> done = new LinkedHashMap<>();
                    done.put("conversationId", prepared.conversationId());
                    done.put("sessionId", prepared.sessionId());
                    done.put("messageId", prepared.assistantMessageId());
                    done.put("citations", citations);
                    done.put("finishReason", finishReason[0]);
                    done.put("inputTokens", usage[0]);
                    done.put("outputTokens", usage[1]);
                    SseEmitterSupport.send(emitter, objectMapper, "done", done);
                    SseEmitterSupport.complete(emitter);
                });
        subscription.set(disposable);
    }

    private void handleChunk(ProviderChunk chunk, StringBuilder buffer, int[] usage, String[] finishReason,
                             SseEmitter emitter, AtomicReference<Disposable> subscription) {
        if (chunk.inputTokens() != null) {
            usage[0] = chunk.inputTokens();
        }
        if (chunk.outputTokens() != null) {
            usage[1] = chunk.outputTokens();
        }
        if (chunk.finishReason() != null) {
            finishReason[0] = chunk.finishReason();
        }
        if (chunk.text() != null && !chunk.text().isEmpty()) {
            buffer.append(chunk.text());
            if (!SseEmitterSupport.send(emitter, objectMapper, "delta", Map.of("text", chunk.text()))) {
                dispose(subscription);
            }
        }
    }

    private List<com.ratvic.search.SearchResult> resultsFor(UUID sessionId) {
        return searchSessionService.sessionResults(sessionId);
    }

    private void dispose(AtomicReference<Disposable> subscription) {
        Disposable disposable = subscription.get();
        if (disposable != null && !disposable.isDisposed()) {
            disposable.dispose();
        }
    }

    private List<SearchResultItem> normalize(List<SearchResultItem> items, int maxResults) {
        if (items == null) {
            return List.of();
        }
        List<SearchResultItem> normalized = new ArrayList<>();
        int maxSnippet = searchProperties.snippetMaxChars();
        for (SearchResultItem item : items) {
            if (item.url() == null || item.url().isBlank() || !item.url().startsWith("http")) {
                continue;
            }
            String title = item.title() == null || item.title().isBlank() ? item.url() : item.title().trim();
            String snippet = item.snippet() == null ? "" : item.snippet().replaceAll("\\s+", " ").trim();
            if (snippet.length() > maxSnippet) {
                snippet = snippet.substring(0, maxSnippet) + "...";
            }
            String url = item.url().length() > MAX_URL_LENGTH ? item.url().substring(0, MAX_URL_LENGTH) : item.url();
            normalized.add(new SearchResultItem(truncate(title, 500), url, snippet, item.publishedAt(),
                    item.score(), item.thumbnailUrl(), item.mediaUrl()));
            if (normalized.size() >= maxResults) {
                break;
            }
        }
        return normalized;
    }

    private String buildPrompt(String query, List<SearchResultItem> items) {
        StringBuilder prompt = new StringBuilder("Question: ").append(query).append("\n\nSources:\n");
        if (items.isEmpty()) {
            prompt.append("(no sources were returned by the search provider)\n");
        }
        int index = 1;
        for (SearchResultItem item : items) {
            prompt.append('[').append(index++).append("] ").append(item.title())
                    .append(" — ").append(item.url()).append('\n')
                    .append(item.snippet() == null ? "" : item.snippet()).append("\n\n");
        }
        prompt.append("Answer the question using the sources above and cite them as [n].");
        return prompt.toString();
    }

    private String resolveModelKey(UUID userId, String query, String requestedModelKey) {
        if (requestedModelKey != null && !requestedModelKey.isBlank() && !"auto".equalsIgnoreCase(requestedModelKey)) {
            return requestedModelKey;
        }
        String userDefault = userService.requireById(userId).getDefaultModelKey();
        List<ModelResponse> available = modelCatalogService.listModels(true, userId);
        String selected = autoModelSelector.select(query, available, userDefault);
        if (selected == null) {
            throw new com.ratvic.common.exception.ProviderNotConfiguredException(
                    "No AI provider is configured. Set at least one provider API key on the backend.");
        }
        return selected;
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static String safeMessage(Throwable error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? "The request failed." : message;
    }
}

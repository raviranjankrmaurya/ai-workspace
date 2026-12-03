package com.ratvic.orchestration;

import com.fasterxml.jackson.core.type.TypeReference;
import com.ratvic.citations.CitationService;
import com.ratvic.citations.dto.CitationResponse;
import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.ProviderException;
import com.ratvic.common.stream.SseEmitterSupport;
import com.ratvic.config.ChatProperties;
import com.ratvic.config.SearchProperties;
import com.ratvic.conversation.Conversation;
import com.ratvic.conversation.ConversationService;
import com.ratvic.conversation.ConversationType;
import com.ratvic.message.Message;
import com.ratvic.message.MessageRole;
import com.ratvic.message.MessageService;
import com.ratvic.message.MessageStatus;
import com.ratvic.message.dto.MessageResponse;
import com.ratvic.model.ModelCatalogService;
import com.ratvic.model.ModelConfiguration;
import com.ratvic.model.dto.ModelResponse;
import com.ratvic.provider.AiProvider;
import com.ratvic.provider.ChatCompletionRequest;
import com.ratvic.provider.ProviderChunk;
import com.ratvic.provider.ProviderRegistry;
import com.ratvic.provider.ProviderResolver;
import com.ratvic.provider.ProviderResult;
import com.ratvic.search.SearchResult;
import com.ratvic.search.SearchSessionService;
import com.ratvic.search.dto.SourceResponse;
import com.ratvic.search.provider.SearchProvider;
import com.ratvic.search.provider.SearchProviderRegistry;
import com.ratvic.search.provider.SearchResultItem;
import com.ratvic.tools.ToolContext;
import com.ratvic.tools.ToolRunner;
import com.ratvic.tools.dto.SearchHit;
import com.ratvic.tools.dto.ToolResultDto;
import com.ratvic.user.UserService;
import com.ratvic.files.FileService;
import com.ratvic.projects.ProjectService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;

@Service
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);
    private static final long SSE_TIMEOUT_MS = 300_000L;

    private final ConversationService conversationService;
    private final MessageService messageService;
    private final ModelCatalogService modelCatalogService;
    private final ProviderRegistry providerRegistry;
    private final ProviderResolver providerResolver;
    private final SearchProviderRegistry searchProviderRegistry;
    private final SearchSessionService searchSessionService;
    private final CitationService citationService;
    private final ToolRunner toolRunner;
    private final AutoModelSelector autoModelSelector;
    private final PromptBuilder promptBuilder;
    private final TokenBudget tokenBudget;
    private final ChatProperties chatProperties;
    private final SearchProperties searchProperties;
    private final UserService userService;
    private final MemoryService memoryService;
    private final FileService fileService;
    private final ProjectService projectService;
    private final ObjectMapper objectMapper;
    private final Executor streamingExecutor;

    public ChatService(ConversationService conversationService,
                       MessageService messageService,
                       ModelCatalogService modelCatalogService,
                       ProviderRegistry providerRegistry,
                       ProviderResolver providerResolver,
                       SearchProviderRegistry searchProviderRegistry,
                       SearchSessionService searchSessionService,
                       CitationService citationService,
                       ToolRunner toolRunner,
                       AutoModelSelector autoModelSelector,
                       PromptBuilder promptBuilder,
                       TokenBudget tokenBudget,
                       ChatProperties chatProperties,
                       SearchProperties searchProperties,
                       UserService userService,
                       MemoryService memoryService,
                       FileService fileService,
                       ProjectService projectService,
                       ObjectMapper objectMapper,
                       @Qualifier("streamingExecutor") Executor streamingExecutor) {
        this.conversationService = conversationService;
        this.messageService = messageService;
        this.modelCatalogService = modelCatalogService;
        this.providerRegistry = providerRegistry;
        this.providerResolver = providerResolver;
        this.searchProviderRegistry = searchProviderRegistry;
        this.searchSessionService = searchSessionService;
        this.citationService = citationService;
        this.toolRunner = toolRunner;
        this.autoModelSelector = autoModelSelector;
        this.promptBuilder = promptBuilder;
        this.tokenBudget = tokenBudget;
        this.chatProperties = chatProperties;
        this.searchProperties = searchProperties;
        this.userService = userService;
        this.memoryService = memoryService;
        this.fileService = fileService;
        this.projectService = projectService;
        this.objectMapper = objectMapper;
        this.streamingExecutor = streamingExecutor;
    }

    /** Grounded context for one turn: retrieved sources plus the session they were stored under. */
    private record Grounding(List<SourceResponse> sources, UUID sessionId) {
        static Grounding empty() {
            return new Grounding(List.of(), null);
        }
    }

    public PreparedChat prepare(UUID userId, UUID conversationId, String content, String requestedModelKey,
                                boolean webSearch) {
        Conversation conversation = conversationService.requireOwned(userId, conversationId, ConversationType.AI_CHAT);
        if (content == null || content.isBlank()) {
            throw new BadRequestException("Message content is required.");
        }
        String modelKey = resolveModelKey(userId, content, requestedModelKey);
        ModelConfiguration model = modelCatalogService.requireModel(modelKey, userId);

        Message userMessage = messageService.append(conversation, MessageRole.USER, content.trim(), modelKey,
                MessageStatus.COMPLETE);
        if ("New chat".equals(conversation.getTitle())) {
            conversation.setTitle(titleFrom(content));
        }
        conversation.setModelKey(modelKey);
        conversationService.touch(conversation);

        Grounding grounding = webSearch ? ground(userId, conversationId, content.trim()) : Grounding.empty();

        Message assistant = messageService.append(conversation, MessageRole.ASSISTANT, "", modelKey,
                MessageStatus.STREAMING);

        ChatCompletionRequest request = buildRequest(userId, conversationId, model, grounding.sources());
        return new PreparedChat(conversationId, assistant.getId(), userMessage.getId(), null, modelKey,
                model.getProvider().getKey(), request, grounding.sources(), grounding.sessionId(), false, userId);
    }

    /** Creates a conversation and prepares its first turn (unified "ask" surface). */
    public PreparedChat prepareNew(UUID userId, String content, String requestedModelKey, boolean webSearch) {
        return prepareNew(userId, content, requestedModelKey, webSearch, null, null);
    }

    public PreparedChat prepareNew(UUID userId, String content, String requestedModelKey, boolean webSearch,
                                   java.util.List<UUID> attachmentIds, UUID projectId) {
        String modelKey = resolveModelKey(userId, content, requestedModelKey);
        Conversation conversation = conversationService.create(userId, ConversationType.AI_CHAT,
                titleFrom(content), modelKey);
        return prepare(userId, conversation.getId(), content, modelKey, webSearch);
    }

    /**
     * Incognito turn: nothing is written to the database — no conversation, no messages, no citations.
     * Grounding still runs through the search tool so the answer can cite real sources.
     */
    public PreparedChat prepareEphemeral(UUID userId, String content, String requestedModelKey, boolean webSearch) {
        return prepareEphemeral(userId, content, requestedModelKey, webSearch, null);
    }

    public PreparedChat prepareEphemeral(UUID userId, String content, String requestedModelKey, boolean webSearch,
                                         java.util.List<UUID> attachmentIds) {
        if (content == null || content.isBlank()) {
            throw new BadRequestException("Message content is required.");
        }
        String modelKey = resolveModelKey(userId, content, requestedModelKey);
        ModelConfiguration model = modelCatalogService.requireModel(modelKey, userId);

        List<SourceResponse> sources = webSearch ? ephemeralSources(userId, content) : List.of();
        String systemPrompt = withContext(userId, null, attachmentIds, sources.isEmpty()
                ? PromptBuilder.DEFAULT_SYSTEM_PROMPT
                : PromptBuilder.groundedSystemPrompt(sources));
        ChatCompletionRequest request = new ChatCompletionRequest(
                model.apiModelId(),
                systemPrompt,
                List.of(com.ratvic.provider.ChatMessage.user(content.trim())),
                chatProperties.defaultTemperature(),
                Math.min(chatProperties.defaultMaxTokens(), model.getMaxOutputTokens()));

        return new PreparedChat(null, UUID.randomUUID(), null, null, modelKey, model.getProvider().getKey(),
                request, sources, null, true, userId);
    }

    /** Profile memory, attached files and project documents, all in one system prompt. */
    private String withContext(UUID userId, UUID projectId, java.util.List<UUID> attachmentIds, String systemPrompt) {
        String files = fileService.contextFor(userId, attachmentIds);
        String project = projectService.contextFor(userId, projectId);
        String merged = systemPrompt + (project.isBlank() ? "" : project) + (files.isBlank() ? "" : files);
        return withMemory(userId, merged);
    }

    /** Adds the user's own profile memory (profession, about, instructions) to a system prompt. */
    private String withMemory(UUID userId, String systemPrompt) {
        String memory = memoryService.suffix(userId);
        return memory.isBlank() ? systemPrompt : systemPrompt + memory;
    }

    /** Retrieves sources for an incognito turn without persisting anything. */
    private List<SourceResponse> ephemeralSources(UUID userId, String query) {
        searchProviderRegistry.requireProvider();
        ToolResultDto result = toolRunner.execute("web_search", ToolContext.of(userId),
                objectMapper.valueToTree(Map.of(
                        "query", query,
                        "maxResults", searchProperties.maxResults())));
        if (!result.success() || result.data() == null) {
            return List.of();
        }
        List<SearchHit> hits = objectMapper.convertValue(result.data(), new TypeReference<List<SearchHit>>() {
        });
        List<SourceResponse> sources = new ArrayList<>();
        int index = 1;
        for (SearchHit hit : hits) {
            sources.add(new SourceResponse(index++, hit.title(), hit.url(), hit.domain(), hit.snippet(),
                    null, hit.publishedAt(), hit.thumbnailUrl(), hit.mediaUrl()));
        }
        return sources;
    }

    public PreparedChat prepareRegenerate(UUID userId, UUID assistantMessageId, String requestedModelKey) {
        Message assistant = messageService.requireOwned(userId, assistantMessageId);
        if (assistant.getRole() != MessageRole.ASSISTANT) {
            throw new BadRequestException("Only assistant messages can be regenerated.");
        }
        Conversation conversation = conversationService.requireOwned(
                userId, assistant.getConversation().getId(), ConversationType.AI_CHAT);

        List<Message> history = messageService.recent(conversation.getId(), chatProperties.historyMessageLimit());
        String lastUserContent = history.stream()
                .filter(message -> message.getRole() == MessageRole.USER)
                .reduce((first, second) -> second)
                .map(Message::getContent)
                .orElseThrow(() -> new BadRequestException("There is no user message to regenerate from."));

        List<Message> withoutTarget = new ArrayList<>();
        for (Message message : history) {
            if (!message.getId().equals(assistantMessageId)) {
                withoutTarget.add(message);
            }
        }

        String modelKey = resolveModelKey(userId, lastUserContent, requestedModelKey);
        ModelConfiguration model = modelCatalogService.requireModel(modelKey, userId);
        messageService.delete(assistantMessageId);

        Message replacement = messageService.append(conversation, MessageRole.ASSISTANT, "", modelKey,
                MessageStatus.STREAMING);
        conversation.setModelKey(modelKey);
        conversationService.touch(conversation);

        ChatCompletionRequest request = new ChatCompletionRequest(
                model.getModelKey(),
                withMemory(userId, PromptBuilder.DEFAULT_SYSTEM_PROMPT),
                promptBuilder.fromHistory(tokenBudget.trim(withoutTarget, chatProperties.tokenBudgetOrDefault())),
                chatProperties.defaultTemperature(),
                Math.min(chatProperties.defaultMaxTokens(), model.getMaxOutputTokens()));

        return new PreparedChat(conversation.getId(), replacement.getId(), null, assistantMessageId, modelKey,
                model.getProvider().getKey(), request, List.of(), null, false, userId);
    }

    /** Generates a reply to an existing user message, dropping anything that followed it. */
    public PreparedChat prepareContinue(UUID userId, UUID userMessageId, String requestedModelKey) {
        Message userMessage = messageService.requireOwned(userId, userMessageId);
        if (userMessage.getRole() != MessageRole.USER) {
            throw new BadRequestException("Only user messages can be continued.");
        }
        Conversation conversation = conversationService.requireOwned(
                userId, userMessage.getConversation().getId(), ConversationType.AI_CHAT);
        messageService.deleteAfter(conversation, userMessage);

        String modelKey = resolveModelKey(userId, userMessage.getContent(), requestedModelKey);
        ModelConfiguration model = modelCatalogService.requireModel(modelKey, userId);
        Message assistant = messageService.append(conversation, MessageRole.ASSISTANT, "", modelKey,
                MessageStatus.STREAMING);
        conversation.setModelKey(modelKey);
        conversationService.touch(conversation);

        ChatCompletionRequest request = buildRequest(userId, conversation.getId(), model, List.of());
        return new PreparedChat(conversation.getId(), assistant.getId(), userMessageId, null, modelKey,
                model.getProvider().getKey(), request, List.of(), null, false, userId);
    }

    private ChatCompletionRequest buildRequest(UUID userId, UUID conversationId, ModelConfiguration model,
                                               List<SourceResponse> sources) {
        List<Message> history = tokenBudget.trim(
                messageService.recent(conversationId, chatProperties.historyMessageLimit()),
                chatProperties.tokenBudgetOrDefault());
        String systemPrompt = withMemory(userId, sources.isEmpty()
                ? PromptBuilder.DEFAULT_SYSTEM_PROMPT
                : PromptBuilder.groundedSystemPrompt(sources));
        return new ChatCompletionRequest(
                model.getModelKey(),
                systemPrompt,
                promptBuilder.fromHistory(history),
                chatProperties.defaultTemperature(),
                Math.min(chatProperties.defaultMaxTokens(), model.getMaxOutputTokens()));
    }

    /** Runs the web search tool and stores its results so citations survive a reload. */
    private Grounding ground(UUID userId, UUID conversationId, String query) {
        SearchProvider provider;
        try {
            provider = searchProviderRegistry.requireProvider();
        } catch (RuntimeException ex) {
            // Grounding was requested but no search provider exists: fail the turn with a clear error.
            throw ex;
        }
        ToolResultDto result;
        try {
            result = toolRunner.execute("web_search", new ToolContext(userId, conversationId, null),
                    objectMapper.valueToTree(Map.of(
                            "query", query,
                            "maxResults", searchProperties.maxResults())));
        } catch (RuntimeException ex) {
            log.warn("Grounding failed for conversation {}: {}", conversationId, ex.getMessage());
            return Grounding.empty();
        }
        if (!result.success() || result.data() == null) {
            return Grounding.empty();
        }
        List<SearchHit> hits = objectMapper.convertValue(result.data(), new TypeReference<List<SearchHit>>() {
        });
        if (hits.isEmpty()) {
            return Grounding.empty();
        }
        List<SearchResultItem> items = hits.stream()
                .map(hit -> new SearchResultItem(hit.title(), hit.url(), hit.snippet(), hit.publishedAt(), null,
                        hit.thumbnailUrl(), hit.mediaUrl()))
                .toList();
        SearchSessionService.Started started = searchSessionService.startForMessage(
                userId, conversationId, null, query, provider.key(), items, List.of(), result.latencyMs());
        List<SourceResponse> sources = started.results().stream().map(SourceResponse::from).toList();
        return new Grounding(sources, started.session().getId());
    }

    public SseEmitter stream(PreparedChat prepared) {
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);
        AtomicReference<Disposable> subscription = new AtomicReference<>();
        emitter.onTimeout(() -> dispose(subscription));
        emitter.onError(error -> dispose(subscription));
        emitter.onCompletion(() -> dispose(subscription));
        streamingExecutor.execute(() -> runStream(prepared, emitter, subscription));
        return emitter;
    }

    public List<MessageResponse> sendSync(UUID userId, UUID conversationId, String content, String requestedModelKey,
                                          boolean webSearch) {
        PreparedChat prepared = prepare(userId, conversationId, content, requestedModelKey, webSearch);
        AiProvider provider = providerResolver.forUser(prepared.userId(), prepared.providerKey());
        StringBuilder buffer = new StringBuilder();
        try {
            ProviderResult result = provider.complete(prepared.request())
                    .block(Duration.ofSeconds(120));
            if (result == null) {
                throw new ProviderException("The provider returned no response.");
            }
            buffer.append(result.text());
            messageService.complete(prepared.assistantMessageId(), result.text(), result.inputTokens(),
                    result.outputTokens(), result.finishReason());
            persistCitations(prepared, result.text());
        } catch (RuntimeException ex) {
            messageService.fail(prepared.assistantMessageId(), buffer.toString(), safeMessage(ex));
            throw ex instanceof com.ratvic.common.exception.ApiException apiException
                    ? apiException
                    : new ProviderException("The model request failed.");
        }
        List<MessageResponse> messages = new ArrayList<>();
        messages.add(MessageResponse.from(messageService.requireOwned(userId, prepared.userMessageId())));
        messages.add(MessageResponse.from(messageService.requireOwned(userId, prepared.assistantMessageId())));
        return messages;
    }

    private void runStream(PreparedChat prepared, SseEmitter emitter, AtomicReference<Disposable> subscription) {
        StringBuilder buffer = new StringBuilder();
        int[] usage = new int[]{0, 0};
        String[] finishReason = new String[]{"stop"};

        Map<String, Object> start = new LinkedHashMap<>();
        start.put("conversationId", prepared.conversationId());
        start.put("messageId", prepared.assistantMessageId());
        start.put("model", prepared.modelKey());
        start.put("provider", prepared.providerKey());
        start.put("grounded", prepared.grounded());
        if (prepared.replacedMessageId() != null) {
            start.put("replacedMessageId", prepared.replacedMessageId());
        }
        start.put("incognito", prepared.ephemeral());
        if (!SseEmitterSupport.send(emitter, objectMapper, "message_start", start)) {
            if (!prepared.ephemeral()) {
                messageService.fail(prepared.assistantMessageId(), "",
                        "Client disconnected before streaming started.");
            }
            SseEmitterSupport.complete(emitter);
            return;
        }
        if (prepared.grounded()) {
            SseEmitterSupport.send(emitter, objectMapper, "sources", Map.of("sources", prepared.sources()));
        }

        AiProvider provider;
        try {
            provider = providerResolver.forUser(prepared.userId(), prepared.providerKey());
        } catch (RuntimeException ex) {
            if (!prepared.ephemeral()) {
                messageService.fail(prepared.assistantMessageId(), "", safeMessage(ex));
            }
            SseEmitterSupport.send(emitter, objectMapper, "error",
                    Map.of("code", "PROVIDER_NOT_CONFIGURED", "message", safeMessage(ex)));
            SseEmitterSupport.complete(emitter);
            return;
        }

        Disposable disposable = provider.stream(prepared.request())
                .subscribe(
                        chunk -> handleChunk(chunk, buffer, usage, finishReason, emitter, subscription),
                        error -> {
                            log.warn("Chat stream failed for conversation {}: {}",
                                    prepared.conversationId(), error.getMessage());
                            if (!prepared.ephemeral()) {
                                messageService.fail(prepared.assistantMessageId(), buffer.toString(),
                                        safeMessage(error));
                            }
                            SseEmitterSupport.send(emitter, objectMapper, "error",
                                    Map.of("code", "PROVIDER_ERROR", "message", safeMessage(error)));
                            SseEmitterSupport.complete(emitter);
                        },
                        () -> {
                            if (!prepared.ephemeral()) {
                                messageService.complete(prepared.assistantMessageId(), buffer.toString(),
                                        usage[0] == 0 ? null : usage[0],
                                        usage[1] == 0 ? null : usage[1],
                                        finishReason[0]);
                            }
                            List<CitationResponse> citations = prepared.ephemeral()
                                    ? ephemeralCitations(prepared, buffer.toString())
                                    : persistCitations(prepared, buffer.toString());
                            Map<String, Object> done = new LinkedHashMap<>();
                            done.put("conversationId", prepared.conversationId());
                            done.put("messageId", prepared.assistantMessageId());
                            done.put("model", prepared.modelKey());
                            done.put("finishReason", finishReason[0]);
                            done.put("inputTokens", usage[0]);
                            done.put("outputTokens", usage[1]);
                            done.put("citations", citations);
                            SseEmitterSupport.send(emitter, objectMapper, "done", done);
                            SseEmitterSupport.complete(emitter);
                        });
        subscription.set(disposable);
    }

    /** Builds citation objects for an incognito answer without touching the database. */
    private List<CitationResponse> ephemeralCitations(PreparedChat prepared, String answer) {
        if (prepared.sources().isEmpty() || answer == null || answer.isBlank()) {
            return List.of();
        }
        Map<Integer, SourceResponse> byIndex = new LinkedHashMap<>();
        prepared.sources().forEach(source -> byIndex.put(source.index(), source));
        List<CitationResponse> citations = new ArrayList<>();
        for (Integer marker : CitationService.extractMarkers(answer)) {
            SourceResponse source = byIndex.get(marker);
            if (source != null) {
                citations.add(new CitationResponse(prepared.assistantMessageId(), marker, source.index(),
                        source.title(), source.url(), source.domain()));
            }
        }
        return citations;
    }

    private List<CitationResponse> persistCitations(PreparedChat prepared, String answer) {
        if (prepared.searchSessionId() == null || answer == null || answer.isBlank()) {
            return List.of();
        }
        List<SearchResult> results = searchSessionService.sessionResults(prepared.searchSessionId());
        return citationService.persist(prepared.assistantMessageId(), answer, results);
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

    private void dispose(AtomicReference<Disposable> subscription) {
        Disposable disposable = subscription.get();
        if (disposable != null && !disposable.isDisposed()) {
            disposable.dispose();
        }
    }

    private String resolveModelKey(UUID userId, String content, String requestedModelKey) {
        if (requestedModelKey != null && !requestedModelKey.isBlank() && !"auto".equalsIgnoreCase(requestedModelKey)) {
            return requestedModelKey;
        }
        String userDefault = userService.requireById(userId).getDefaultModelKey();
        List<ModelResponse> available = modelCatalogService.listModels(true, userId);
        String selected = autoModelSelector.select(content, available, userDefault);
        if (selected == null) {
            throw new com.ratvic.common.exception.ProviderNotConfiguredException(
                    "No AI provider is configured. Set at least one provider API key on the backend.");
        }
        return selected;
    }

    private static String safeMessage(Throwable error) {
        String message = error.getMessage();
        return message == null || message.isBlank() ? "The model request failed." : message;
    }

    private static String titleFrom(String content) {
        String single = content.replaceAll("\\s+", " ").trim();
        return single.length() <= 60 ? single : single.substring(0, 57) + "...";
    }
}

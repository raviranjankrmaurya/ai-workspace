package com.ratvic.orchestration;

import com.ratvic.artifacts.ConversationExportService;
import com.ratvic.citations.CitationService;
import com.ratvic.artifacts.document.DocumentFormat;
import com.ratvic.artifacts.dto.ArtifactResponse;
import com.ratvic.common.api.ApiResponse;
import com.ratvic.common.api.PageResult;
import com.ratvic.conversation.Conversation;
import com.ratvic.conversation.ConversationService;
import com.ratvic.conversation.ConversationType;
import com.ratvic.conversation.dto.ConversationDetail;
import com.ratvic.conversation.dto.ConversationSummary;
import com.ratvic.conversation.dto.CreateConversationRequest;
import com.ratvic.conversation.dto.UpdateConversationRequest;
import com.ratvic.message.MessageService;
import com.ratvic.message.dto.MessageResponse;
import com.ratvic.message.dto.EditMessageRequest;
import com.ratvic.message.dto.RegenerateRequest;
import com.ratvic.message.dto.SendMessageRequest;
import com.ratvic.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/chat")
public class ChatController {

    private final ChatService chatService;
    private final ConversationService conversationService;
    private final MessageService messageService;
    private final ConversationExportService exportService;
    private final CitationService citationService;

    public ChatController(ChatService chatService,
                          ConversationService conversationService,
                          MessageService messageService,
                          ConversationExportService exportService,
                          CitationService citationService) {
        this.chatService = chatService;
        this.conversationService = conversationService;
        this.messageService = messageService;
        this.exportService = exportService;
        this.citationService = citationService;
    }

    @PostMapping("/conversations")
    public ResponseEntity<ApiResponse<ConversationSummary>> create(
            @AuthenticationPrincipal UserPrincipal principal,
            @Valid @RequestBody(required = false) CreateConversationRequest request) {
        CreateConversationRequest payload = request == null
                ? new CreateConversationRequest(null, null, null)
                : request;
        Conversation conversation = conversationService.createFromRequest(
                principal.id(), payload, ConversationType.AI_CHAT);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(ConversationSummary.from(conversation)));
    }

    @GetMapping("/conversations")
    public ApiResponse<List<ConversationSummary>> list(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        PageResult<ConversationSummary> result = conversationService.list(
                principal.id(), ConversationType.AI_CHAT, query, page, size);
        return ApiResponse.ok(result.content(), result.meta());
    }

    @GetMapping("/conversations/{id}")
    public ApiResponse<ConversationDetail> detail(@AuthenticationPrincipal UserPrincipal principal,
                                                  @PathVariable UUID id) {
        Conversation conversation = conversationService.requireOwned(
                principal.id(), id, ConversationType.AI_CHAT);
        var messages = messageService.list(conversation.getId());
        var citations = citationService.forMessages(messages.stream().map(MessageResponse::id).toList());
        return ApiResponse.ok(new ConversationDetail(
                ConversationSummary.from(conversation), messages, citations));
    }

    @PatchMapping("/conversations/{id}")
    public ApiResponse<ConversationSummary> rename(@AuthenticationPrincipal UserPrincipal principal,
                                                   @PathVariable UUID id,
                                                   @Valid @RequestBody UpdateConversationRequest request) {
        return ApiResponse.ok(conversationService.rename(
                principal.id(), id, request.title(), ConversationType.AI_CHAT));
    }

    @DeleteMapping("/conversations/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        conversationService.delete(principal.id(), id, ConversationType.AI_CHAT);
        return ApiResponse.ok(null);
    }

    /** Turns the latest answer into a PDF, Word, PowerPoint or HTML file the viewer can open. */
    @PostMapping("/conversations/{id}/export")
    public ApiResponse<ArtifactResponse> export(@AuthenticationPrincipal UserPrincipal principal,
                                                @PathVariable UUID id,
                                                @RequestParam(name = "format", defaultValue = "pdf") String format,
                                                @RequestParam(name = "title", required = false) String title) {
        return ApiResponse.ok(exportService.export(principal.id(), id, DocumentFormat.parse(format), title));
    }

    @PostMapping("/conversations/{id}/messages")
    public ApiResponse<List<MessageResponse>> send(@AuthenticationPrincipal UserPrincipal principal,
                                                   @PathVariable UUID id,
                                                   @Valid @RequestBody SendMessageRequest request) {
        return ApiResponse.ok(chatService.sendSync(principal.id(), id, request.content(), request.modelKey(),
                request.webSearchEnabled()));
    }

    @PostMapping(value = "/conversations/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal UserPrincipal principal,
                             @PathVariable UUID id,
                             @Valid @RequestBody SendMessageRequest request) {
        PreparedChat prepared = chatService.prepare(principal.id(), id, request.content(), request.modelKey(),
                request.webSearchEnabled());
        return chatService.stream(prepared);
    }

    @PatchMapping("/messages/{id}")
    public ApiResponse<MessageResponse> editMessage(@AuthenticationPrincipal UserPrincipal principal,
                                                    @PathVariable UUID id,
                                                    @Valid @RequestBody EditMessageRequest request) {
        return ApiResponse.ok(MessageResponse.from(
                messageService.updateUserMessage(principal.id(), id, request.content())));
    }

    @PostMapping(value = "/messages/{id}/continue", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter continueConversation(@AuthenticationPrincipal UserPrincipal principal,
                                           @PathVariable UUID id,
                                           @RequestBody(required = false) RegenerateRequest request) {
        String modelKey = request == null ? null : request.modelKey();
        PreparedChat prepared = chatService.prepareContinue(principal.id(), id, modelKey);
        return chatService.stream(prepared);
    }

    @PostMapping(value = "/messages/{id}/regenerate", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter regenerate(@AuthenticationPrincipal UserPrincipal principal,
                                 @PathVariable UUID id,
                                 @RequestBody(required = false) RegenerateRequest request) {
        String modelKey = request == null ? null : request.modelKey();
        PreparedChat prepared = chatService.prepareRegenerate(principal.id(), id, modelKey);
        return chatService.stream(prepared);
    }
}

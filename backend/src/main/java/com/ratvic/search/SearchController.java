package com.ratvic.search;

import com.ratvic.citations.CitationService;
import com.ratvic.citations.dto.CitationResponse;
import com.ratvic.common.api.ApiResponse;
import com.ratvic.common.api.PageResult;
import com.ratvic.conversation.ConversationService;
import com.ratvic.conversation.ConversationType;
import com.ratvic.conversation.dto.ConversationSummary;
import com.ratvic.message.MessageService;
import com.ratvic.message.dto.MessageResponse;
import com.ratvic.search.dto.SearchAnswerResponse;
import com.ratvic.search.dto.SearchDetailResponse;
import com.ratvic.search.dto.SearchHistoryItem;
import com.ratvic.search.dto.SearchRequest;
import com.ratvic.search.dto.SourceResponse;
import com.ratvic.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
@RequestMapping("/api/v1/search")
public class SearchController {

    private final SearchService searchService;
    private final SearchSessionService searchSessionService;
    private final ConversationService conversationService;
    private final MessageService messageService;
    private final CitationService citationService;

    public SearchController(SearchService searchService,
                            SearchSessionService searchSessionService,
                            ConversationService conversationService,
                            MessageService messageService,
                            CitationService citationService) {
        this.searchService = searchService;
        this.searchSessionService = searchSessionService;
        this.conversationService = conversationService;
        this.messageService = messageService;
        this.citationService = citationService;
    }

    @PostMapping
    public ApiResponse<SearchAnswerResponse> search(@AuthenticationPrincipal UserPrincipal principal,
                                                    @Valid @RequestBody SearchRequest request) {
        return ApiResponse.ok(searchService.searchSync(principal.id(), request));
    }

    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal UserPrincipal principal,
                             @Valid @RequestBody SearchRequest request) {
        SearchPrepared prepared = searchService.prepare(principal.id(), request);
        return searchService.stream(prepared);
    }

    @GetMapping("/history")
    public ApiResponse<List<SearchHistoryItem>> history(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        PageResult<ConversationSummary> conversations = conversationService.list(
                principal.id(), ConversationType.AI_SEARCH, query, page, size);
        return ApiResponse.ok(searchSessionService.history(principal.id(), conversations.content()),
                conversations.meta());
    }

    @GetMapping("/history/{id}")
    public ApiResponse<SearchDetailResponse> historyDetail(@AuthenticationPrincipal UserPrincipal principal,
                                                           @PathVariable UUID id) {
        List<MessageResponse> messages = messageService.list(id);
        List<UUID> messageIds = messages.stream().map(MessageResponse::id).toList();
        List<CitationResponse> citations = citationService.forMessages(messageIds);
        return ApiResponse.ok(searchSessionService.detail(principal.id(), id, messages, citations));
    }

    @DeleteMapping("/history/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        conversationService.delete(principal.id(), id, ConversationType.AI_SEARCH);
        return ApiResponse.ok(null);
    }

    @GetMapping("/history/{id}/sources")
    public ApiResponse<List<SourceResponse>> sources(@AuthenticationPrincipal UserPrincipal principal,
                                                     @PathVariable UUID id) {
        return ApiResponse.ok(searchSessionService.sources(principal.id(), id));
    }
}

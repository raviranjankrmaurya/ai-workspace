package com.ratvic.conversation;

import com.ratvic.common.api.ApiResponse;
import com.ratvic.common.api.PageResult;
import com.ratvic.conversation.dto.ConversationDetail;
import com.ratvic.conversation.dto.ConversationSummary;
import com.ratvic.conversation.dto.UpdateConversationRequest;
import com.ratvic.message.MessageService;
import com.ratvic.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/conversations")
public class ConversationController {

    private final ConversationService conversationService;
    private final MessageService messageService;

    public ConversationController(ConversationService conversationService, MessageService messageService) {
        this.conversationService = conversationService;
        this.messageService = messageService;
    }

    @GetMapping
    public ApiResponse<List<ConversationSummary>> list(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(name = "type", required = false) String type,
            @RequestParam(name = "q", required = false) String query,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size) {
        PageResult<ConversationSummary> result = conversationService.list(
                principal.id(), ConversationService.parseType(type), query, page, size);
        return ApiResponse.ok(result.content(), result.meta());
    }

    @GetMapping("/{id}")
    public ApiResponse<ConversationDetail> detail(@AuthenticationPrincipal UserPrincipal principal,
                                                  @PathVariable UUID id) {
        Conversation conversation = conversationService.requireOwned(principal.id(), id);
        return ApiResponse.ok(new ConversationDetail(
                ConversationSummary.from(conversation), messageService.list(id)));
    }

    @PatchMapping("/{id}")
    public ApiResponse<ConversationSummary> rename(@AuthenticationPrincipal UserPrincipal principal,
                                                   @PathVariable UUID id,
                                                   @Valid @RequestBody UpdateConversationRequest request) {
        return ApiResponse.ok(conversationService.update(principal.id(), id, request.title(), request.pinned(),
                request.archived(), null));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable UUID id) {
        conversationService.delete(principal.id(), id, null);
        return ApiResponse.ok(null);
    }
}

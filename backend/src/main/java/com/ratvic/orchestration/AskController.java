package com.ratvic.orchestration;

import com.ratvic.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/ask")
public class AskController {

    private final AskService askService;

    public AskController(AskService askService) {
        this.askService = askService;
    }

    /**
     * Unified streaming endpoint used by the home surface.
     *
     * <p>SEARCH mode grounds the turn in live web sources and streams them before the first token.
     * CHAT mode answers from the model alone. With {@code incognito: true} nothing is persisted:
     * no conversation, no messages, no citations.</p>
     */
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@AuthenticationPrincipal UserPrincipal principal,
                             @Valid @RequestBody AskRequest request) {
        return askService.stream(principal.id(), request);
    }
}

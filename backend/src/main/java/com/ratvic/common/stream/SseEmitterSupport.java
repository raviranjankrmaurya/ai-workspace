package com.ratvic.common.stream;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;

/** Small helper that keeps SSE framing and JSON encoding in one place. */
public final class SseEmitterSupport {

    private static final Logger log = LoggerFactory.getLogger(SseEmitterSupport.class);

    private SseEmitterSupport() {
    }

    public static boolean send(SseEmitter emitter, ObjectMapper mapper, String event, Object payload) {
        try {
            emitter.send(SseEmitter.event().name(event).data(mapper.writeValueAsString(payload)));
            return true;
        } catch (IOException | IllegalStateException ex) {
            log.debug("SSE client disconnected while sending event {}", event);
            return false;
        }
    }

    public static void complete(SseEmitter emitter) {
        try {
            emitter.complete();
        } catch (RuntimeException ex) {
            log.debug("SSE emitter already completed");
        }
    }
}

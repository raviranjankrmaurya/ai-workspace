package com.ratvic.orchestration;

import com.ratvic.model.dto.ModelResponse;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Deterministic model routing used when the client asks for "auto".
 *
 * <p>The heuristic is intentionally simple and explainable: long or code-shaped prompts go to the
 * strongest available tier, very short conversational prompts go to the fastest tier, everything
 * else uses the balanced tier. A user-level default model always wins.</p>
 */
@Component
public class AutoModelSelector {

    private static final Set<String> CODE_HINTS = Set.of(
            "code", "function", "class", "refactor", "stack trace", "exception", "compile", "sql",
            "regex", "api", "bug", "typescript", "java", "python", "kubernetes", "docker");

    private static final int LONG_PROMPT_CHARS = 3000;
    private static final int SHORT_PROMPT_CHARS = 160;

    public String select(String prompt, List<ModelResponse> available, String userDefaultModelKey) {
        List<ModelResponse> candidates = available.stream().filter(ModelResponse::available).toList();
        if (candidates.isEmpty()) {
            return null;
        }
        if (userDefaultModelKey != null && !userDefaultModelKey.isBlank()) {
            Optional<ModelResponse> preferred = candidates.stream()
                    .filter(model -> model.modelKey().equals(userDefaultModelKey))
                    .findFirst();
            if (preferred.isPresent()) {
                return preferred.get().modelKey();
            }
        }

        String text = prompt == null ? "" : prompt.toLowerCase(Locale.ROOT);
        boolean looksLikeCode = CODE_HINTS.stream().anyMatch(text::contains)
                || text.contains("```") || text.contains("public static void");
        String desiredTier;
        if (text.length() > LONG_PROMPT_CHARS || looksLikeCode) {
            desiredTier = "POWERFUL";
        } else if (text.length() < SHORT_PROMPT_CHARS && !looksLikeCode) {
            desiredTier = "FAST";
        } else {
            desiredTier = "BALANCED";
        }

        return pickTier(candidates, desiredTier)
                .or(() -> pickTier(candidates, "BALANCED"))
                .or(() -> candidates.stream().min(Comparator.comparing(ModelResponse::displayName)))
                .map(ModelResponse::modelKey)
                .orElse(null);
    }

    private Optional<ModelResponse> pickTier(List<ModelResponse> candidates, String tier) {
        return candidates.stream()
                .filter(model -> tier.equalsIgnoreCase(model.tier()))
                .sorted(Comparator.comparing(ModelResponse::displayName))
                .findFirst();
    }
}

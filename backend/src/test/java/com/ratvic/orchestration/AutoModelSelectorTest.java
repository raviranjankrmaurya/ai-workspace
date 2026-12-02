package com.ratvic.orchestration;

import com.ratvic.model.dto.ModelResponse;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AutoModelSelectorTest {

    private final AutoModelSelector selector = new AutoModelSelector();

    private ModelResponse model(String key, String tier, boolean available) {
        return new ModelResponse(key, key, "openai", tier, 128000, 4096, List.of("chat"), true, false, false,
                available);
    }

    private final List<ModelResponse> models = List.of(
            model("fast-1", "FAST", true),
            model("balanced-1", "BALANCED", true),
            model("powerful-1", "POWERFUL", true),
            model("unconfigured-powerful", "POWERFUL", false));

    @Test
    void routesLongPromptsToPowerfulTier() {
        String prompt = "Summarise this design document. ".repeat(120);
        assertThat(selector.select(prompt, models, null)).isEqualTo("powerful-1");
    }

    @Test
    void routesCodeQuestionsToPowerfulTier() {
        assertThat(selector.select("Why does this Java exception happen in my function?", models, null))
                .isEqualTo("powerful-1");
    }

    @Test
    void routesShortChatterToFastTier() {
        assertThat(selector.select("hello there", models, null)).isEqualTo("fast-1");
    }

    @Test
    void usesUserDefaultWhenAvailable() {
        assertThat(selector.select("hello", models, "balanced-1")).isEqualTo("balanced-1");
    }

    @Test
    void ignoresUnavailableModels() {
        assertThat(selector.select("write a kubernetes manifest", models, null)).isEqualTo("powerful-1");
        assertThat(selector.select("write a kubernetes manifest",
                List.of(model("only-fast", "FAST", true)), null)).isEqualTo("only-fast");
    }

    @Test
    void returnsNullWhenNothingIsAvailable() {
        assertThat(selector.select("hello", List.of(model("x", "FAST", false)), null)).isNull();
    }
}

package com.ratvic.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.chat")
public record ChatProperties(
        int historyMessageLimit,
        double defaultTemperature,
        int defaultMaxTokens,
        int historyTokenBudget) {

    public int tokenBudgetOrDefault() {
        return historyTokenBudget <= 0 ? 6000 : historyTokenBudget;
    }
}

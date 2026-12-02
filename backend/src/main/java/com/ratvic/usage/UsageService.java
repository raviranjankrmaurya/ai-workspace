package com.ratvic.usage;

import com.ratvic.cache.CacheService;
import com.ratvic.config.CacheProperties;
import com.ratvic.conversation.ConversationRepository;
import com.ratvic.conversation.ConversationType;
import com.ratvic.message.MessageRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class UsageService {

    public record UsageSummary(long messages, long inputTokens, long outputTokens, long chatConversations,
                               long searchConversations) {
    }

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final CacheService cacheService;
    private final CacheProperties cacheProperties;

    public UsageService(MessageRepository messageRepository, ConversationRepository conversationRepository,
                        CacheService cacheService, CacheProperties cacheProperties) {
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.cacheService = cacheService;
        this.cacheProperties = cacheProperties;
    }

    @Transactional(readOnly = true)
    public UsageSummary summary(UUID userId) {
        String key = "usage:" + userId;
        UsageSummary cached = cacheService.get(key, UsageSummary.class).orElse(null);
        if (cached != null) {
            return cached;
        }
        Object[] totals = messageRepository.totalsForUser(userId);
        long inputTokens = totals != null && totals[0] != null ? ((Number) totals[0]).longValue() : 0L;
        long outputTokens = totals != null && totals[1] != null ? ((Number) totals[1]).longValue() : 0L;
        long messages = totals != null && totals[2] != null ? ((Number) totals[2]).longValue() : 0L;
        UsageSummary summary = new UsageSummary(
                messages,
                inputTokens,
                outputTokens,
                conversationRepository.countByUserIdAndType(userId, ConversationType.AI_CHAT),
                conversationRepository.countByUserIdAndType(userId, ConversationType.AI_SEARCH));
        cacheService.put(key, summary, cacheProperties.usageTtl());
        return summary;
    }
}

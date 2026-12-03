package com.ratvic.direct;

import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.NotFoundException;
import com.ratvic.model.ModelCatalogService;
import com.ratvic.model.ModelConfiguration;
import com.ratvic.orchestration.MemoryService;
import com.ratvic.provider.AiProvider;
import com.ratvic.provider.ChatCompletionRequest;
import com.ratvic.provider.ChatMessage;
import com.ratvic.provider.ProviderResolver;
import com.ratvic.provider.ProviderResult;
import com.ratvic.user.AppUser;
import com.ratvic.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Direct messages between two people. The assistant only speaks when someone writes {@code @ratvic},
 * which keeps a human conversation human unless it is explicitly invited.
 */
@Service
public class DirectService {

    private static final Logger log = LoggerFactory.getLogger(DirectService.class);
    private static final String AI_HANDLE = "@ratvic";

    private final DirectThreadRepository threadRepository;
    private final DirectMessageRepository messageRepository;
    private final UserRepository userRepository;
    private final ModelCatalogService modelCatalogService;
    private final ProviderResolver providerResolver;
    private final MemoryService memoryService;

    public DirectService(DirectThreadRepository threadRepository, DirectMessageRepository messageRepository,
                         UserRepository userRepository, ModelCatalogService modelCatalogService,
                         ProviderResolver providerResolver, MemoryService memoryService) {
        this.threadRepository = threadRepository;
        this.messageRepository = messageRepository;
        this.userRepository = userRepository;
        this.modelCatalogService = modelCatalogService;
        this.providerResolver = providerResolver;
        this.memoryService = memoryService;
    }

    public record ThreadResponse(UUID id, String peerUsername, String peerDisplayName, String lastMessage,
                                 String updatedAt) {
    }

    public record MessageResponse(UUID id, String kind, String senderUsername, String senderDisplayName,
                                  String content, UUID fileId, String createdAt) {
    }

    @Transactional(readOnly = true)
    public List<ThreadResponse> threads(UUID userId) {
        return threadRepository.findAllForUser(userId).stream().map(thread -> {
            AppUser peer = userRepository.findById(thread.peerOf(userId)).orElse(null);
            DirectMessage last = messageRepository.findFirstByThreadIdOrderByCreatedAtDesc(thread.getId());
            return new ThreadResponse(thread.getId(),
                    peer == null ? "unknown" : peer.getUsername(),
                    peer == null ? "Unknown" : peer.getDisplayName(),
                    last == null ? "" : last.getContent(),
                    thread.getUpdatedAt().toString());
        }).toList();
    }

    @Transactional
    public ThreadResponse open(UUID userId, String username) {
        AppUser peer = userRepository.findByUsernameIgnoreCase(username.replaceFirst("^@", "").trim())
                .orElseThrow(() -> new NotFoundException("No user with that username."));
        if (peer.getId().equals(userId)) {
            throw new BadRequestException("You cannot message yourself.");
        }
        DirectThread thread = threadRepository.findByUserAAndUserB(min(userId, peer.getId()), max(userId, peer.getId()))
                .orElseGet(() -> threadRepository.save(new DirectThread(userId, peer.getId())));
        return new ThreadResponse(thread.getId(), peer.getUsername(), peer.getDisplayName(), "",
                thread.getUpdatedAt().toString());
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> messages(UUID userId, UUID threadId) {
        DirectThread thread = requireThread(userId, threadId);
        List<MessageResponse> result = new ArrayList<>();
        for (DirectMessage message : messageRepository.findByThreadIdOrderByCreatedAtAsc(thread.getId())) {
            AppUser sender = message.getSenderId() == null ? null
                    : userRepository.findById(message.getSenderId()).orElse(null);
            result.add(new MessageResponse(message.getId(), message.getSenderKind().name(),
                    sender == null ? "ratvic" : sender.getUsername(),
                    sender == null ? "Ratvic" : sender.getDisplayName(),
                    message.getContent(), message.getFileId(), message.getCreatedAt().toString()));
        }
        return result;
    }

    /** Stores the message, then answers as the assistant when {@code @ratvic} is mentioned. */
    @Transactional
    public List<MessageResponse> send(UUID userId, UUID threadId, String content, UUID fileId) {
        DirectThread thread = requireThread(userId, threadId);
        String text = content == null ? "" : content.trim();
        if (text.isEmpty() && fileId == null) {
            throw new BadRequestException("Write a message or attach a file.");
        }
        messageRepository.save(new DirectMessage(thread.getId(), userId, DirectMessage.SenderKind.USER, text, fileId));
        thread.touch();
        threadRepository.save(thread);

        if (text.toLowerCase().contains(AI_HANDLE)) {
            String answer = answerAsAssistant(userId, thread, text);
            messageRepository.save(new DirectMessage(thread.getId(), null, DirectMessage.SenderKind.AI, answer, null));
        }
        return messages(userId, threadId);
    }

    private String answerAsAssistant(UUID userId, DirectThread thread, String prompt) {
        try {
            String modelKey = modelCatalogService.defaultModelKey();
            ModelConfiguration model = modelCatalogService.requireModel(modelKey, userId);
            AiProvider provider = providerResolver.forUser(userId, model.getProvider().getKey());

            List<ChatMessage> history = new ArrayList<>();
            for (DirectMessage message : messageRepository.findByThreadIdOrderByCreatedAtAsc(thread.getId())) {
                if (message.getSenderKind() == DirectMessage.SenderKind.AI) {
                    history.add(ChatMessage.assistant(message.getContent()));
                } else if (!message.getContent().isBlank()) {
                    history.add(ChatMessage.user(message.getContent()));
                }
            }
            String systemPrompt = """
                    You are Ratvic, invited into a direct conversation between two people. Answer the message
                    that mentions @ratvic, briefly and usefully. Do not speak again until you are mentioned.
                    """ + memoryService.suffix(userId);

            ChatCompletionRequest request = new ChatCompletionRequest(model.apiModelId(), systemPrompt,
                    history, 0.4, 800);
            ProviderResult result = provider.complete(request).block(Duration.ofSeconds(90));
            String answer = result == null || result.text() == null || result.text().isBlank()
                    ? "I could not reach a model for that one. Try again in a moment."
                    : result.text().trim();
            return answer;
        } catch (RuntimeException ex) {
            log.warn("Assistant reply in direct thread failed: {}", ex.getMessage());
            return "I could not answer that: " + ex.getMessage();
        }
    }

    private DirectThread requireThread(UUID userId, UUID threadId) {
        DirectThread thread = threadRepository.findById(threadId)
                .orElseThrow(() -> new NotFoundException("Conversation not found."));
        if (!thread.involves(userId)) {
            throw new NotFoundException("Conversation not found.");
        }
        return thread;
    }

    private static UUID min(UUID a, UUID b) {
        return a.compareTo(b) <= 0 ? a : b;
    }

    private static UUID max(UUID a, UUID b) {
        return a.compareTo(b) <= 0 ? b : a;
    }
}

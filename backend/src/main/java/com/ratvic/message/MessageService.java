package com.ratvic.message;

import com.ratvic.common.exception.NotFoundException;
import com.ratvic.conversation.Conversation;
import com.ratvic.message.dto.MessageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class MessageService {

    private final MessageRepository messageRepository;

    public MessageService(MessageRepository messageRepository) {
        this.messageRepository = messageRepository;
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> list(UUID conversationId) {
        return messageRepository.findByConversationIdOrderByCreatedAtAscIdAsc(conversationId).stream()
                .map(MessageResponse::from)
                .toList();
    }

    /** Returns the most recent messages in chronological order. */
    @Transactional(readOnly = true)
    public List<Message> recent(UUID conversationId, int limit) {
        List<Message> recent = new ArrayList<>(
                messageRepository.findRecent(conversationId, PageRequest.of(0, Math.max(limit, 1))));
        Collections.reverse(recent);
        return recent;
    }

    @Transactional
    public Message append(Conversation conversation, MessageRole role, String content, String modelKey,
                          MessageStatus status) {
        return messageRepository.save(new Message(conversation, role, content, modelKey, status));
    }

    @Transactional
    public Message requireOwned(UUID userId, UUID messageId) {
        return messageRepository.findOwned(messageId, userId)
                .orElseThrow(() -> new NotFoundException("Message not found."));
    }

    @Transactional
    public Message save(Message message) {
        return messageRepository.save(message);
    }

    @Transactional
    public void delete(UUID messageId) {
        messageRepository.deleteById(messageId);
    }

    /** Updates the text of a user message in place. */
    @Transactional
    public Message updateUserMessage(UUID userId, UUID messageId, String content) {
        Message message = requireOwned(userId, messageId);
        if (message.getRole() != MessageRole.USER) {
            throw new com.ratvic.common.exception.BadRequestException("Only user messages can be edited.");
        }
        message.setContent(content.trim());
        return messageRepository.save(message);
    }

    /** Deletes every message that follows the anchor in the conversation. */
    @Transactional
    public void deleteAfter(Conversation conversation, Message anchor) {
        List<Message> all = messageRepository.findByConversationIdOrderByCreatedAtAscIdAsc(conversation.getId());
        List<Message> toDelete = new ArrayList<>();
        boolean reached = false;
        for (Message message : all) {
            if (reached) {
                toDelete.add(message);
            }
            if (message.getId().equals(anchor.getId())) {
                reached = true;
            }
        }
        if (!toDelete.isEmpty()) {
            messageRepository.deleteByIds(toDelete.stream().map(Message::getId).toList());
        }
    }

    /** Persists the final text of a streamed assistant message. */
    @Transactional
    public void complete(UUID messageId, String content, Integer inputTokens, Integer outputTokens,
                         String finishReason) {
        messageRepository.findById(messageId).ifPresent(message -> {
            message.setContent(content == null ? "" : content);
            message.setStatus(MessageStatus.COMPLETE);
            message.setInputTokens(inputTokens);
            message.setOutputTokens(outputTokens);
            message.setFinishReason(finishReason);
            message.setErrorMessage(null);
            messageRepository.save(message);
        });
    }

    /** Marks a message as failed, keeping whatever partial text arrived. */
    @Transactional
    public void fail(UUID messageId, String partialContent, String errorMessage) {
        messageRepository.findById(messageId).ifPresent(message -> {
            if (partialContent != null && !partialContent.isEmpty()) {
                message.setContent(partialContent);
            }
            message.setStatus(MessageStatus.FAILED);
            String trimmed = errorMessage == null ? "The model request failed." : errorMessage;
            message.setErrorMessage(trimmed.length() > 500 ? trimmed.substring(0, 500) : trimmed);
            messageRepository.save(message);
        });
    }
}

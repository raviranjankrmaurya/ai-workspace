package com.ratvic.persistence;

import com.ratvic.conversation.Conversation;
import com.ratvic.conversation.ConversationRepository;
import com.ratvic.conversation.ConversationType;
import com.ratvic.user.AppUser;
import com.ratvic.user.Role;
import com.ratvic.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@ActiveProfiles("test")
class ConversationRepositoryTest {

    @Autowired
    private ConversationRepository conversationRepository;

    @Autowired
    private UserRepository userRepository;

    private AppUser user(String email) {
        return userRepository.save(new AppUser(email, "hash", "Tester", Role.USER));
    }

    @Test
    void filtersConversationsByTypeAndOwner() {
        AppUser owner = user("owner@example.com");
        AppUser other = user("other@example.com");

        conversationRepository.save(new Conversation(owner.getId(), ConversationType.AI_CHAT, "Learn Rust", null));
        conversationRepository.save(new Conversation(owner.getId(), ConversationType.AI_SEARCH,
                "Spring Boot updates", null));
        conversationRepository.save(new Conversation(other.getId(), ConversationType.AI_CHAT, "Someone else", null));

        Page<Conversation> chats = conversationRepository.findByUserIdAndTypeOrderByUpdatedAtDesc(
                owner.getId(), ConversationType.AI_CHAT, PageRequest.of(0, 10));
        Page<Conversation> searches = conversationRepository.findByUserIdAndTypeOrderByUpdatedAtDesc(
                owner.getId(), ConversationType.AI_SEARCH, PageRequest.of(0, 10));

        assertThat(chats.getContent()).extracting(Conversation::getTitle).containsExactly("Learn Rust");
        assertThat(searches.getContent()).extracting(Conversation::getTitle)
                .containsExactly("Spring Boot updates");
        assertThat(conversationRepository.countByUserIdAndType(owner.getId(), ConversationType.AI_CHAT))
                .isEqualTo(1);
    }

    @Test
    void findsOnlyOwnedConversations() {
        AppUser owner = user("owner2@example.com");
        Conversation conversation = conversationRepository.save(
                new Conversation(owner.getId(), ConversationType.AI_CHAT, "Private", null));

        assertThat(conversationRepository.findByIdAndUserId(conversation.getId(), owner.getId())).isPresent();
        assertThat(conversationRepository.findByIdAndUserId(conversation.getId(), UUID.randomUUID())).isEmpty();
    }
}

package com.ratvic.conversation;

import com.ratvic.common.exception.BadRequestException;
import com.ratvic.common.exception.NotFoundException;
import com.ratvic.user.AppUser;
import com.ratvic.user.Role;
import com.ratvic.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@ActiveProfiles("test")
class ConversationServiceTest {

    @Autowired
    private ConversationRepository repository;

    @Autowired
    private UserRepository userRepository;

    private ConversationService service;
    private AppUser owner;
    private AppUser stranger;

    @BeforeEach
    void setUp() {
        service = new ConversationService(repository);
        owner = userRepository.save(new AppUser("owner@test.com", "hash", "Owner", Role.USER));
        stranger = userRepository.save(new AppUser("stranger@test.com", "hash", "Stranger", Role.USER));
    }

    @Test
    void hidesConversationsOwnedByOtherUsers() {
        Conversation conversation = service.create(owner.getId(), ConversationType.AI_CHAT, "Mine", "gpt-4o");

        assertThat(service.requireOwned(owner.getId(), conversation.getId())).isNotNull();
        assertThatThrownBy(() -> service.requireOwned(stranger.getId(), conversation.getId()))
                .isInstanceOf(NotFoundException.class);
    }

    @Test
    void rejectsTypeMismatch() {
        Conversation search = service.create(owner.getId(), ConversationType.AI_SEARCH, "Query", null);

        assertThatThrownBy(() -> service.requireOwned(owner.getId(), search.getId(), ConversationType.AI_CHAT))
                .isInstanceOf(BadRequestException.class);
        assertThat(service.requireOwned(owner.getId(), search.getId(), ConversationType.AI_SEARCH)).isNotNull();
    }

    @Test
    void truncatesLongTitlesAndAppliesDefaults() {
        Conversation created = service.create(owner.getId(), ConversationType.AI_CHAT, "x".repeat(400), null);
        assertThat(created.getTitle()).hasSize(300);

        Conversation untitled = service.create(owner.getId(), ConversationType.AI_SEARCH, "  ", null);
        assertThat(untitled.getTitle()).isEqualTo("New search");
    }

    @Test
    void deletesOnlyOwnedConversations() {
        Conversation conversation = service.create(owner.getId(), ConversationType.AI_CHAT, "Delete me", null);

        assertThatThrownBy(() -> service.delete(stranger.getId(), conversation.getId(), ConversationType.AI_CHAT))
                .isInstanceOf(NotFoundException.class);
        assertThat(repository.findById(conversation.getId())).isPresent();

        service.delete(owner.getId(), conversation.getId(), ConversationType.AI_CHAT);
        assertThat(repository.findById(conversation.getId())).isEmpty();
    }
}

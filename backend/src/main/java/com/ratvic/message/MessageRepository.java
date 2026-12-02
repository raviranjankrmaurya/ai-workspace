package com.ratvic.message;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MessageRepository extends JpaRepository<Message, UUID> {

    List<Message> findByConversationIdOrderByCreatedAtAscIdAsc(UUID conversationId);

    @Query("""
            select m from Message m
            where m.conversation.id = :conversationId
            order by m.createdAt desc, m.id desc
            """)
    List<Message> findRecent(@Param("conversationId") UUID conversationId, org.springframework.data.domain.Pageable pageable);

    @Query("""
            select m from Message m
            where m.id = :messageId and m.conversation.userId = :userId
            """)
    Optional<Message> findOwned(@Param("messageId") UUID messageId, @Param("userId") UUID userId);

    long countByConversationId(UUID conversationId);

    void deleteByConversationId(UUID conversationId);

    @org.springframework.data.jpa.repository.Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Message m where m.id in :ids")
    void deleteByIds(@Param("ids") java.util.Collection<UUID> ids);

    @Query("""
            select coalesce(sum(m.inputTokens), 0), coalesce(sum(m.outputTokens), 0), count(m)
            from Message m
            where m.conversation.userId = :userId and m.role = com.ratvic.message.MessageRole.ASSISTANT
            """)
    Object[] totalsForUser(@Param("userId") UUID userId);
}

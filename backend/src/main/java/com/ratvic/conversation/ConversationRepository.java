package com.ratvic.conversation;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository extends JpaRepository<Conversation, UUID> {

    @Query("""
            select c from Conversation c
            where c.userId = :userId and c.type = :type and c.archived = false
            order by c.pinned desc, c.updatedAt desc
            """)
    Page<Conversation> findActive(@Param("userId") UUID userId, @Param("type") ConversationType type,
                                  Pageable pageable);

    @Query("""
            select c from Conversation c
            where c.userId = :userId and c.type = :type
              and lower(c.title) like lower(concat('%', :q, '%'))
            order by c.updatedAt desc
            """)
    Page<Conversation> search(@Param("userId") UUID userId,
                              @Param("type") ConversationType type,
                              @Param("q") String q,
                              Pageable pageable);

    Optional<Conversation> findByIdAndUserId(UUID id, UUID userId);

    long countByUserIdAndType(UUID userId, ConversationType type);

    long countByUserId(UUID userId);
}

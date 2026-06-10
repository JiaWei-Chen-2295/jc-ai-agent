package fun.javierchen.jcaiagentbackend.repository;

import fun.javierchen.jcaiagentbackend.chat.model.entity.ChatSession;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public interface ChatSessionRepository extends JpaRepository<ChatSession, String>,
        JpaSpecificationExecutor<ChatSession> {

    Optional<ChatSession> findByChatId(String chatId);

    Optional<ChatSession> findByChatIdAndTenantIdAndUserId(String chatId, Long tenantId, Long userId);

    default List<ChatSession> listByUser(Long tenantId, Long userId, String appCode,
                                         LocalDateTime beforeLastMessageAt, String beforeChatId,
                                         Pageable pageable) {
        return findAll(chatSessionSpec(tenantId, userId, appCode, beforeLastMessageAt, beforeChatId),
                pageable).getContent();
    }

    default List<ChatSession> listByAdmin(Long tenantId, Long userId, String appCode,
                                          LocalDateTime beforeLastMessageAt, String beforeChatId,
                                          Pageable pageable) {
        return findAll(chatSessionSpec(tenantId, userId, appCode, beforeLastMessageAt, beforeChatId),
                pageable).getContent();
    }

    private static Specification<ChatSession> chatSessionSpec(Long tenantId, Long userId, String appCode,
                                                              LocalDateTime beforeLastMessageAt, String beforeChatId) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("appCode"), appCode));
            if (tenantId != null) {
                predicates.add(cb.equal(root.get("tenantId"), tenantId));
            }
            if (userId != null) {
                predicates.add(cb.equal(root.get("userId"), userId));
            }
            if (beforeLastMessageAt != null) {
                if (StringUtils.hasText(beforeChatId)) {
                    predicates.add(cb.or(
                            cb.lessThan(root.get("lastMessageAt"), beforeLastMessageAt),
                            cb.and(
                                    cb.equal(root.get("lastMessageAt"), beforeLastMessageAt),
                                    cb.lessThan(root.get("chatId"), beforeChatId))));
                } else {
                    predicates.add(cb.lessThan(root.get("lastMessageAt"), beforeLastMessageAt));
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }
}

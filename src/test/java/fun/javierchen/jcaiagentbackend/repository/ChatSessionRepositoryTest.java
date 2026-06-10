package fun.javierchen.jcaiagentbackend.repository;

import fun.javierchen.jcaiagentbackend.chat.model.entity.ChatSession;
import fun.javierchen.jcaiagentbackend.constant.ChatConstant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class ChatSessionRepositoryTest {

    @Autowired
    private ChatSessionRepository repository;

    @Test
    void listByUser_shouldSupportNullAndCursorParameters() {
        Long tenantId = System.nanoTime();
        Long userId = tenantId + 1;
        LocalDateTime baseTime = LocalDateTime.of(2026, 5, 31, 8, 0);

        ChatSession newest = saveSession(tenantId, userId, "c-" + UUID.randomUUID(), baseTime.plusMinutes(2));
        ChatSession sameTimeHighId = saveSession(tenantId, userId, "z-" + UUID.randomUUID(), baseTime.plusMinutes(1));
        ChatSession sameTimeLowId = saveSession(tenantId, userId, "a-" + UUID.randomUUID(), baseTime.plusMinutes(1));
        ChatSession oldest = saveSession(tenantId, userId, "b-" + UUID.randomUUID(), baseTime);

        List<ChatSession> firstPage = repository.listByUser(
                tenantId, userId, ChatConstant.APP_CODE_STUDY_FRIEND,
                null, null, sessionPageRequest(10));

        assertThat(firstPage)
                .extracting(ChatSession::getChatId)
                .containsExactly(newest.getChatId(), sameTimeHighId.getChatId(),
                        sameTimeLowId.getChatId(), oldest.getChatId());

        List<ChatSession> beforeTimeOnly = repository.listByUser(
                tenantId, userId, ChatConstant.APP_CODE_STUDY_FRIEND,
                baseTime.plusMinutes(1), null, sessionPageRequest(10));

        assertThat(beforeTimeOnly)
                .extracting(ChatSession::getChatId)
                .containsExactly(oldest.getChatId());

        List<ChatSession> beforeTimeAndChatId = repository.listByUser(
                tenantId, userId, ChatConstant.APP_CODE_STUDY_FRIEND,
                sameTimeHighId.getLastMessageAt(), sameTimeHighId.getChatId(), sessionPageRequest(10));

        assertThat(beforeTimeAndChatId)
                .extracting(ChatSession::getChatId)
                .containsExactly(sameTimeLowId.getChatId(), oldest.getChatId());
    }

    @Test
    void listByAdmin_shouldSupportOptionalFiltersWithoutNullSqlParameters() {
        Long tenantId = System.nanoTime();
        Long userId = tenantId + 1;
        ChatSession session = saveSession(tenantId, userId, "admin-" + UUID.randomUUID(), LocalDateTime.now());

        List<ChatSession> sessions = repository.listByAdmin(
                null, null, ChatConstant.APP_CODE_STUDY_FRIEND,
                null, null, sessionPageRequest(10));

        assertThat(sessions)
                .extracting(ChatSession::getChatId)
                .contains(session.getChatId());
    }

    private ChatSession saveSession(Long tenantId, Long userId, String chatId, LocalDateTime lastMessageAt) {
        ChatSession session = new ChatSession();
        session.setChatId(chatId);
        session.setTenantId(tenantId);
        session.setUserId(userId);
        session.setAppCode(ChatConstant.APP_CODE_STUDY_FRIEND);
        session.setTitle("Cursor Test");
        session.setModelId("qwen-test");
        session.setLastMessageAt(lastMessageAt);
        session.setCreatedAt(lastMessageAt);
        session.setUpdatedAt(lastMessageAt);
        return repository.saveAndFlush(session);
    }

    private PageRequest sessionPageRequest(int limit) {
        return PageRequest.of(0, limit,
                Sort.by(Sort.Order.desc("lastMessageAt"), Sort.Order.desc("chatId")));
    }
}

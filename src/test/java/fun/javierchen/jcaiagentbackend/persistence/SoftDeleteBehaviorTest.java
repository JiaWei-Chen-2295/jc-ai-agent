package fun.javierchen.jcaiagentbackend.persistence;

import fun.javierchen.jcaiagentbackend.chat.model.entity.ChatSession;
import fun.javierchen.jcaiagentbackend.constant.ChatConstant;
import fun.javierchen.jcaiagentbackend.constant.TenantConstant;
import fun.javierchen.jcaiagentbackend.constant.UserConstant;
import fun.javierchen.jcaiagentbackend.model.entity.AiModelConfig;
import fun.javierchen.jcaiagentbackend.model.entity.Tenant;
import fun.javierchen.jcaiagentbackend.model.entity.TenantUser;
import fun.javierchen.jcaiagentbackend.model.entity.User;
import fun.javierchen.jcaiagentbackend.model.entity.enums.AgentPhase;
import fun.javierchen.jcaiagentbackend.model.entity.enums.ConceptMastery;
import fun.javierchen.jcaiagentbackend.model.entity.enums.Difficulty;
import fun.javierchen.jcaiagentbackend.model.entity.enums.GapType;
import fun.javierchen.jcaiagentbackend.model.entity.enums.KnowledgeGapStatus;
import fun.javierchen.jcaiagentbackend.model.entity.enums.QuestionType;
import fun.javierchen.jcaiagentbackend.model.entity.enums.QuizMode;
import fun.javierchen.jcaiagentbackend.model.entity.enums.QuizStatus;
import fun.javierchen.jcaiagentbackend.model.entity.enums.Severity;
import fun.javierchen.jcaiagentbackend.model.entity.enums.TopicType;
import fun.javierchen.jcaiagentbackend.model.entity.quiz.AgentExecutionLog;
import fun.javierchen.jcaiagentbackend.model.entity.quiz.QuestionResponse;
import fun.javierchen.jcaiagentbackend.model.entity.quiz.QuizQuestion;
import fun.javierchen.jcaiagentbackend.model.entity.quiz.QuizSession;
import fun.javierchen.jcaiagentbackend.model.entity.quiz.UnmasteredKnowledge;
import fun.javierchen.jcaiagentbackend.model.entity.quiz.UserKnowledgeState;
import fun.javierchen.jcaiagentbackend.rag.model.entity.StudyFriendDocument;
import fun.javierchen.jcaiagentbackend.rag.model.enums.DocumentStatus;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
class SoftDeleteBehaviorTest {

    @Autowired
    private EntityManager entityManager;

    @Test
    void hibernateSoftDeleteKeepsRowsAndHidesThemFromJpaQueries() {
        assertSoftDelete(User.class, this::newUser, User::getId, "id", "\"user\"", "id", "is_delete");
        assertSoftDelete(Tenant.class, this::newTenant, Tenant::getId, "id", "tenant", "id", "is_delete");
        assertSoftDelete(TenantUser.class, this::newTenantUser, TenantUser::getId, "id", "tenant_user", "id", "is_delete");
        assertSoftDelete(AiModelConfig.class, this::newAiModelConfig,
                AiModelConfig::getId, "id", "ai_model_config", "id", "is_delete");
        assertSoftDelete(ChatSession.class, this::newChatSession,
                ChatSession::getChatId, "chatId", "chat_session", "chat_id", "is_deleted");
        assertSoftDelete(StudyFriendDocument.class, this::newStudyFriendDocument,
                StudyFriendDocument::getId, "id", "study_friend_document", "id", "is_delete");
        assertSoftDelete(QuizSession.class, this::newQuizSession,
                QuizSession::getId, "id", "quiz_session", "id", "is_delete");
        assertSoftDelete(QuizQuestion.class, this::newQuizQuestion,
                QuizQuestion::getId, "id", "quiz_question", "id", "is_delete");
        assertSoftDelete(QuestionResponse.class, this::newQuestionResponse,
                QuestionResponse::getId, "id", "question_response", "id", "is_delete");
        assertSoftDelete(UserKnowledgeState.class, this::newUserKnowledgeState,
                UserKnowledgeState::getId, "id", "user_knowledge_state", "id", "is_delete");
        assertSoftDelete(UnmasteredKnowledge.class, this::newUnmasteredKnowledge,
                UnmasteredKnowledge::getId, "id", "unmastered_knowledge", "id", "is_delete");
        assertSoftDelete(AgentExecutionLog.class, this::newAgentExecutionLog,
                AgentExecutionLog::getId, "id", "agent_execution_log", "id", "is_delete");
    }

    private <T, ID> void assertSoftDelete(Class<T> entityClass,
                                          Supplier<T> factory,
                                          Function<T, ID> idGetter,
                                          String idAttribute,
                                          String tableName,
                                          String idColumn,
                                          String deleteColumn) {
        T entity = factory.get();
        entityManager.persist(entity);
        entityManager.flush();

        ID id = idGetter.apply(entity);
        entityManager.clear();

        T managed = entityManager.find(entityClass, id);
        assertThat(managed).as(entityClass.getSimpleName() + " should be visible before delete").isNotNull();

        entityManager.remove(managed);
        entityManager.flush();
        entityManager.clear();

        assertThat(entityManager.find(entityClass, id))
                .as(entityClass.getSimpleName() + " should be hidden by Hibernate soft delete")
                .isNull();

        Long jpaVisibleCount = entityManager
                .createQuery("SELECT COUNT(e) FROM " + entityClass.getSimpleName()
                        + " e WHERE e." + idAttribute + " = :id", Long.class)
                .setParameter("id", id)
                .getSingleResult();
        assertThat(jpaVisibleCount)
                .as(entityClass.getSimpleName() + " should not be returned by ordinary JPQL")
                .isZero();

        assertThat(nativeCount(tableName, idColumn, id))
                .as(entityClass.getSimpleName() + " physical row should remain")
                .isOne();
        assertThat(nativeCount(tableName, idColumn, id, deleteColumn))
                .as(entityClass.getSimpleName() + " physical row should be marked deleted")
                .isOne();
    }

    private long nativeCount(String tableName, String idColumn, Object id) {
        Number count = (Number) entityManager
                .createNativeQuery("SELECT COUNT(*) FROM " + tableName + " WHERE " + idColumn + " = ?")
                .setParameter(1, id)
                .getSingleResult();
        return count.longValue();
    }

    private long nativeCount(String tableName, String idColumn, Object id, String deleteColumn) {
        Number count = (Number) entityManager
                .createNativeQuery("SELECT COUNT(*) FROM " + tableName
                        + " WHERE " + idColumn + " = ? AND " + deleteColumn + " = 1")
                .setParameter(1, id)
                .getSingleResult();
        return count.longValue();
    }

    private User newUser() {
        User user = new User();
        user.setUserAccount("soft-delete-user-" + UUID.randomUUID());
        user.setUserPassword("encoded-password");
        user.setUserName("Soft Delete User");
        user.setUserRole(UserConstant.DEFAULT_ROLE);
        return user;
    }

    private Tenant newTenant() {
        Tenant tenant = new Tenant();
        tenant.setTenantName("soft-delete-tenant-" + UUID.randomUUID());
        tenant.setTenantType(TenantConstant.TENANT_TYPE_TEAM);
        tenant.setOwnerUserId(10001L);
        return tenant;
    }

    private TenantUser newTenantUser() {
        TenantUser tenantUser = new TenantUser();
        tenantUser.setTenantId(System.nanoTime());
        tenantUser.setUserId(System.nanoTime() + 1);
        tenantUser.setRole(TenantConstant.TENANT_ROLE_MEMBER);
        return tenantUser;
    }

    private AiModelConfig newAiModelConfig() {
        AiModelConfig config = new AiModelConfig();
        config.setProvider("dashscope");
        config.setModelId("soft-delete-model-" + UUID.randomUUID());
        config.setModelName("qwen-test");
        config.setDisplayName("Soft Delete Model");
        config.setEnabled(true);
        config.setSortOrder(99);
        return config;
    }

    private ChatSession newChatSession() {
        ChatSession session = new ChatSession();
        session.setChatId("soft-delete-chat-" + UUID.randomUUID());
        session.setTenantId(10001L);
        session.setUserId(10002L);
        session.setAppCode(ChatConstant.APP_CODE_STUDY_FRIEND);
        session.setTitle("Soft Delete Chat");
        session.setModelId("qwen3-max");
        session.setLastMessageAt(LocalDateTime.now());
        return session;
    }

    private StudyFriendDocument newStudyFriendDocument() {
        StudyFriendDocument document = new StudyFriendDocument();
        document.setTenantId(10001L);
        document.setOwnerUserId(10002L);
        document.setFileName("soft-delete.pdf");
        document.setFilePath("upload_file/soft-delete.pdf");
        document.setFileType("pdf");
        document.setStatus(DocumentStatus.UPLOADED);
        return document;
    }

    private QuizSession newQuizSession() {
        QuizSession session = new QuizSession();
        session.setTenantId(10001L);
        session.setUserId(10002L);
        session.setQuizMode(QuizMode.ADAPTIVE);
        session.setStatus(QuizStatus.IN_PROGRESS);
        session.setDocumentScope(List.of(1L));
        session.setStartedAt(LocalDateTime.now());
        session.setCreateTime(LocalDateTime.now());
        session.setUpdateTime(LocalDateTime.now());
        return session;
    }

    private QuizSession persistedQuizSession() {
        QuizSession session = newQuizSession();
        entityManager.persist(session);
        return session;
    }

    private QuizQuestion persistedQuizQuestion() {
        QuizQuestion question = newQuizQuestion();
        entityManager.persist(question);
        return question;
    }

    private QuizQuestion newQuizQuestion() {
        QuizQuestion question = new QuizQuestion();
        question.setSession(persistedQuizSession());
        question.setTenantId(10001L);
        question.setQuestionNo(1);
        question.setQuestionText("What is soft delete?");
        question.setQuestionType(QuestionType.SINGLE_CHOICE);
        question.setOptions(List.of("Update flag", "Drop table"));
        question.setCorrectAnswer("Update flag");
        question.setDifficulty(Difficulty.EASY);
        question.setRelatedConcept("soft-delete");
        return question;
    }

    private QuestionResponse newQuestionResponse() {
        QuizQuestion question = persistedQuizQuestion();
        QuestionResponse response = new QuestionResponse();
        response.setSession(question.getSession());
        response.setQuestion(question);
        response.setTenantId(10001L);
        response.setUserId(10002L);
        response.setUserAnswer("Update flag");
        response.setIsCorrect(true);
        response.setScore(100);
        response.setResponseTimeMs(1200);
        response.setHesitationDetected(false);
        response.setConfusionDetected(false);
        response.setConceptMastery(ConceptMastery.MASTERED);
        return response;
    }

    private UserKnowledgeState newUserKnowledgeState() {
        UserKnowledgeState state = new UserKnowledgeState();
        state.setTenantId(10001L);
        state.setUserId(10002L);
        state.setTopicType(TopicType.CONCEPT);
        state.setTopicId("soft-delete-" + UUID.randomUUID());
        state.setTopicName("Soft Delete");
        state.setUnderstandingDepth(80);
        state.setCognitiveLoadScore(20);
        state.setStabilityScore(90);
        state.setTotalQuestions(1);
        state.setCorrectAnswers(1);
        return state;
    }

    private UnmasteredKnowledge newUnmasteredKnowledge() {
        UnmasteredKnowledge gap = new UnmasteredKnowledge();
        gap.setTenantId(10001L);
        gap.setUserId(10002L);
        gap.setConceptName("soft-delete-gap-" + UUID.randomUUID());
        gap.setGapType(GapType.CONCEPTUAL);
        gap.setGapDescription("Needs to distinguish logical and physical deletion.");
        gap.setSeverity(Severity.MEDIUM);
        gap.setStatus(KnowledgeGapStatus.ACTIVE);
        gap.setFailureCount(1);
        return gap;
    }

    private AgentExecutionLog newAgentExecutionLog() {
        AgentExecutionLog log = new AgentExecutionLog();
        log.setSession(persistedQuizSession());
        log.setTenantId(10001L);
        log.setIteration(1);
        log.setPhase(AgentPhase.THOUGHT);
        log.setToolName("soft-delete-test");
        log.setTimestamp(LocalDateTime.now());
        log.setExecutionTimeMs(10);
        return log;
    }
}

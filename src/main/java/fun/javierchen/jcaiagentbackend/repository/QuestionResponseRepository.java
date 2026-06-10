package fun.javierchen.jcaiagentbackend.repository;

import fun.javierchen.jcaiagentbackend.model.entity.enums.ConceptMastery;
import fun.javierchen.jcaiagentbackend.model.entity.quiz.QuestionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * 题目回答 Repository
 *
 * @author JavierChen
 */
public interface QuestionResponseRepository extends JpaRepository<QuestionResponse, UUID>,
        JpaSpecificationExecutor<QuestionResponse> {

    // ==================== 基本查询 ====================

    /**
     * 根据ID查询未删除的回答 (默认)
     */
    default Optional<QuestionResponse> findActiveById(UUID id) {
        return findById(id);
    }

    /**
     * 查询会话的所有回答
     */
    List<QuestionResponse> findBySessionIdOrderByCreateTimeAsc(UUID sessionId);

    /**
     * 查询会话的所有回答 (默认)
     */
    default List<QuestionResponse> findActiveBySessionId(UUID sessionId) {
        return findBySessionIdOrderByCreateTimeAsc(sessionId);
    }

    /**
     * 查询题目的所有回答
     */
    List<QuestionResponse> findByQuestionId(UUID questionId);

    /**
     * 查询题目的所有回答 (默认)
     */
    default List<QuestionResponse> findActiveByQuestionId(UUID questionId) {
        return findByQuestionId(questionId);
    }

    /**
     * 检查题目是否已被回答
     */
    default boolean existsByQuestionId(UUID questionId) {
        return !findByQuestionId(questionId).isEmpty();
    }

    /**
     * 查询用户的所有回答
     */
    List<QuestionResponse> findByUserIdOrderByCreateTimeDesc(Long userId);

    /**
     * 查询用户的所有回答 (默认)
     */
    default List<QuestionResponse> findActiveByUserId(Long userId) {
        return findByUserIdOrderByCreateTimeDesc(userId);
    }

    // ==================== 正确率统计 ====================

    /**
     * 统计会话的正确回答数
     */
    long countBySessionIdAndIsCorrect(UUID sessionId, Boolean isCorrect);

    /**
     * 统计会话的正确回答数 (默认)
     */
    default long countCorrectBySessionId(UUID sessionId) {
        return countBySessionIdAndIsCorrect(sessionId, true);
    }

    /**
     * 统计会话的总回答数
     */
    long countBySessionId(UUID sessionId);

    /**
     * 统计会话的总回答数 (默认)
     */
    default long countActiveBySessionId(UUID sessionId) {
        return countBySessionId(sessionId);
    }

    /**
     * 统计用户的正确回答数
     */
    long countByUserIdAndIsCorrect(Long userId, Boolean isCorrect);

    /**
     * 统计用户的正确回答数 (默认)
     */
    default long countCorrectByUserId(Long userId) {
        return countByUserIdAndIsCorrect(userId, true);
    }

    /**
     * 统计用户的总回答数
     */
    long countByUserId(Long userId);

    /**
     * 统计用户的总回答数 (默认)
     */
    default long countActiveByUserId(Long userId) {
        return countByUserId(userId);
    }

    // ==================== 认知分析查询 ====================

    /**
     * 查询会话中检测到犹豫的回答
     */
    List<QuestionResponse> findBySessionIdAndHesitationDetected(UUID sessionId, Boolean hesitationDetected);

    /**
     * 查询会话中检测到困惑的回答
     */
    List<QuestionResponse> findBySessionIdAndConfusionDetected(UUID sessionId, Boolean confusionDetected);

    /**
     * 查询会话中指定掌握程度的回答
     */
    List<QuestionResponse> findBySessionIdAndConceptMastery(UUID sessionId, ConceptMastery conceptMastery);

    /**
     * 计算会话的平均响应时间
     */
    @Query("SELECT AVG(r.responseTimeMs) FROM QuestionResponse r " +
            "WHERE r.session.id = :sessionId")
    Double findAvgResponseTimeBySessionId(@Param("sessionId") UUID sessionId);

    /**
     * 计算用户的平均响应时间
     */
    @Query("SELECT AVG(r.responseTimeMs) FROM QuestionResponse r " +
            "WHERE r.userId = :userId")
    Double findAvgResponseTimeByUserId(@Param("userId") Long userId);

    /**
     * 查询会话中响应时间超过阈值的回答
     */
    @Query("SELECT r FROM QuestionResponse r " +
            "WHERE r.session.id = :sessionId " +
            "AND r.responseTimeMs > :threshold")
    List<QuestionResponse> findSlowResponsesBySessionId(
            @Param("sessionId") UUID sessionId,
            @Param("threshold") Integer threshold);

    // ==================== 复杂统计 ====================

    /**
     * 按掌握程度统计会话的回答
     */
    @Query(value = """
            SELECT concept_mastery, COUNT(*) as count
            FROM question_response
            WHERE session_id = :sessionId AND is_delete = 0
            GROUP BY concept_mastery
            """, nativeQuery = true)
    List<Object[]> countByMasteryForSession(@Param("sessionId") UUID sessionId);

    /**
     * 查询用户在特定知识点上的回答
     */
    @Query("SELECT r FROM QuestionResponse r " +
            "JOIN r.question q " +
            "WHERE r.userId = :userId " +
            "AND q.relatedConcept = :concept " +
            "ORDER BY r.createTime DESC")
    List<QuestionResponse> findByUserIdAndConcept(
            @Param("userId") Long userId,
            @Param("concept") String concept);

    /**
     * 统计用户在特定知识点上的正确率
     */
    @Query("SELECT COUNT(r) FROM QuestionResponse r " +
            "JOIN r.question q " +
            "WHERE r.userId = :userId " +
            "AND q.relatedConcept = :concept " +
            "AND r.isCorrect = true")
    Long countCorrectByUserIdAndConcept(
            @Param("userId") Long userId,
            @Param("concept") String concept);

    /**
     * 统计用户在特定知识点上的总回答数
     */
    @Query("SELECT COUNT(r) FROM QuestionResponse r " +
            "JOIN r.question q " +
            "WHERE r.userId = :userId " +
            "AND q.relatedConcept = :concept")
    Long countByUserIdAndConcept(
            @Param("userId") Long userId,
            @Param("concept") String concept);

    /**
     * 分页查询用户的回答历史
     */
    Page<QuestionResponse> findByUserId(Long userId, Pageable pageable);

    /**
     * 查询用户最近的错误回答
     */
    @Query("SELECT r FROM QuestionResponse r " +
            "WHERE r.userId = :userId " +
            "AND r.isCorrect = false " +
            "ORDER BY r.createTime DESC")
    List<QuestionResponse> findRecentWrongAnswersByUserId(
            @Param("userId") Long userId, Pageable pageable);
}

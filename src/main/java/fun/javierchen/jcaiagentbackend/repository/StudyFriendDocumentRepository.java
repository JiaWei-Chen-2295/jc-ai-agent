package fun.javierchen.jcaiagentbackend.repository;

import fun.javierchen.jcaiagentbackend.rag.model.entity.StudyFriendDocument;
import fun.javierchen.jcaiagentbackend.rag.model.enums.DocumentStatus;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface StudyFriendDocumentRepository extends JpaRepository<StudyFriendDocument, Long> {

    Optional<StudyFriendDocument> findByIdAndTenantId(Long id, Long tenantId);

    long countByTenantId(Long tenantId);

    long countByTenantIdAndStatus(Long tenantId, DocumentStatus status);

    Optional<StudyFriendDocument> findFirstByFileNameAndFileTypeAndTenantIdOrderByCreatedAtDesc(
            String fileName, String fileType, Long tenantId);

    default StudyFriendDocument findByFileNameAndType(String fileName, String fileType, Long tenantId) {
        return findFirstByFileNameAndFileTypeAndTenantIdOrderByCreatedAtDesc(fileName, fileType, tenantId)
                .orElse(null);
    }

    @Modifying
    @Transactional
    @Query("""
            UPDATE StudyFriendDocument d
            SET d.status = :status,
                d.errorMessage = :errorMessage,
                d.updatedAt = CURRENT_TIMESTAMP
            WHERE d.id = :id
            """)
    void updateStatus(@Param("id") Long id,
                      @Param("status") DocumentStatus status,
                      @Param("errorMessage") String errorMessage);

    List<StudyFriendDocument> findByStatusOrderByUpdatedAtAsc(DocumentStatus status);

    default List<StudyFriendDocument> findFailedDocuments(int limit) {
        return findByStatusOrderByUpdatedAtAsc(DocumentStatus.FAILED, PageRequest.of(0, limit));
    }

    List<StudyFriendDocument> findByStatusOrderByUpdatedAtAsc(DocumentStatus status, org.springframework.data.domain.Pageable pageable);

    List<StudyFriendDocument> findByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
            DocumentStatus status, LocalDateTime updatedAt, org.springframework.data.domain.Pageable pageable);

    default List<StudyFriendDocument> findTimeoutIndexingDocuments(int timeoutMinutes) {
        return findByStatusAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                DocumentStatus.INDEXING,
                LocalDateTime.now().minusMinutes(timeoutMinutes),
                PageRequest.of(0, 10));
    }

    @Transactional
    default void deleteByIdAndTenantId(Long id, Long tenantId) {
        findByIdAndTenantId(id, tenantId).ifPresent(this::delete);
    }

    List<StudyFriendDocument> findAllByOrderByCreatedAtDesc();

    List<StudyFriendDocument> findAllByTenantIdOrderByCreatedAtDesc(Long tenantId);

    default List<StudyFriendDocument> findAllByTenantId(Long tenantId) {
        return findAllByTenantIdOrderByCreatedAtDesc(tenantId);
    }

    List<StudyFriendDocument> findByIdInOrderByCreatedAtDesc(List<Long> ids);

    default List<StudyFriendDocument> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return findByIdInOrderByCreatedAtDesc(ids);
    }

    List<StudyFriendDocument> findByIdInAndTenantIdOrderByCreatedAtDesc(List<Long> ids, Long tenantId);

    default List<StudyFriendDocument> findByIdsAndTenantId(List<Long> ids, Long tenantId) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return findByIdInAndTenantIdOrderByCreatedAtDesc(ids, tenantId);
    }
}

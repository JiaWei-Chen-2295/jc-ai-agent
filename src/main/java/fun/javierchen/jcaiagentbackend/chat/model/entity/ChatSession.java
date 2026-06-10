package fun.javierchen.jcaiagentbackend.chat.model.entity;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;
import org.hibernate.type.NumericBooleanConverter;

import java.time.LocalDateTime;

@Entity
@Table(name = "chat_session")
@SoftDelete(strategy = SoftDeleteType.DELETED, columnName = "is_deleted", converter = NumericBooleanConverter.class)
@Data
@Schema(description = "Chat session entity")
public class ChatSession {

    @Schema(description = "Chat session id")
    @Id
    @Column(name = "chat_id", nullable = false, length = 64)
    private String chatId;

    @Schema(description = "Tenant id")
    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Schema(description = "User id")
    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Schema(description = "App code")
    @Column(name = "app_code", nullable = false, length = 64)
    private String appCode;

    @Schema(description = "Session title")
    @Column(name = "title", length = 255)
    private String title;

    @Schema(description = "Last message timestamp")
    @Column(name = "last_message_at", nullable = false)
    private LocalDateTime lastMessageAt;

    @Schema(description = "Created time")
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Schema(description = "Updated time")
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Schema(description = "Soft delete flag")
    @Column(name = "is_deleted", nullable = false, insertable = false, updatable = false)
    private Integer isDeleted;

    @Schema(description = "Selected AI model ID for this session")
    @Column(name = "model_id", nullable = false, length = 64)
    private String modelId;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (lastMessageAt == null) {
            lastMessageAt = now;
        }
        if (isDeleted == null) {
            isDeleted = 0;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

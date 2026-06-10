package fun.javierchen.jcaiagentbackend.rag.model.entity;

import fun.javierchen.jcaiagentbackend.rag.model.enums.DocumentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import lombok.Data;
import org.hibernate.annotations.SoftDelete;
import org.hibernate.annotations.SoftDeleteType;
import org.hibernate.type.NumericBooleanConverter;

import java.time.LocalDateTime;

/**
 * 学习助手文档实体
 * 对应表 study_friend_document
 *
 * @author JavierChen
 */
@Entity
@Table(name = "study_friend_document")
@SoftDelete(strategy = SoftDeleteType.DELETED, columnName = "is_delete", converter = NumericBooleanConverter.class)
@Data
@Schema(description = "学习助手文档信息")
public class StudyFriendDocument {

    /**
     * 主键ID
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    @Schema(description = "主键 ID", example = "1")
    private Long id;

    /**
     * 租户 ID
     */
    @Column(name = "tenant_id", nullable = false)
    @Schema(description = "租户 ID", example = "100")
    private Long tenantId;

    /**
     * 归属用户 ID
     */
    @Column(name = "owner_user_id", nullable = false)
    @Schema(description = "归属用户 ID", example = "1")
    private Long ownerUserId;

    /**
     * 文件名
     */
    @Column(name = "file_name", nullable = false, length = 255)
    @Schema(description = "文件名", example = "demo.pdf")
    private String fileName;

    /**
     * 文件存储路径
     */
    @Column(name = "file_path", nullable = false, columnDefinition = "TEXT")
    @Schema(description = "文件存储路径（相对路径）", example = "/upload_file/demo.pdf")
    private String filePath;

    /**
     * 文件类型 (pdf/pptx/docx/image/md)
     */
    @Column(name = "file_type", nullable = false, length = 32)
    @Schema(description = "文件类型 (pdf/pptx/docx/image/md)", example = "pdf")
    private String fileType;

    /**
     * 文档处理状态：UPLOADED | INDEXING | INDEXED | FAILED
     */
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    @Schema(description = "文档处理状态：UPLOADED | INDEXING | INDEXED | FAILED", example = "INDEXED")
    private DocumentStatus status;

    /**
     * 失败原因
     */
    @Column(name = "error_message", columnDefinition = "TEXT")
    @Schema(description = "失败原因，仅在处理失败时返回", example = "解析失败：不支持的格式")
    private String errorMessage;

    /**
     * 创建时间
     */
    @Column(name = "created_at", nullable = false, updatable = false)
    @Schema(description = "创建时间", example = "2025-01-12T08:00:00")
    private LocalDateTime createdAt;

    /**
     * 更新时间
     */
    @Column(name = "updated_at", nullable = false)
    @Schema(description = "更新时间", example = "2025-01-12T08:10:00")
    private LocalDateTime updatedAt;

    @Column(name = "is_delete", nullable = false, insertable = false, updatable = false)
    @Schema(description = "软删除标记")
    private Integer isDelete = 0;

    @PrePersist
    public void prePersist() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
        if (isDelete == null) {
            isDelete = 0;
        }
    }

    @PreUpdate
    public void preUpdate() {
        updatedAt = LocalDateTime.now();
    }
}

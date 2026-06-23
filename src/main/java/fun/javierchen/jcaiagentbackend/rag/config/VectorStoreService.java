package fun.javierchen.jcaiagentbackend.rag.config;

import fun.javierchen.jcaiagentbackend.rag.elasticsearch.service.EsKeywordSearchService;
import fun.javierchen.jcaiagentbackend.utils.VectorStoreFilterUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 向量存储服务
 * 提供向量的写入、查询、删除等操作
 *
 * @author JavierChen
 */
@Service
@Slf4j
public class VectorStoreService {

    private final VectorStore tenantSafeVectorStore;
    private final EsKeywordSearchService esKeywordSearchService;
    private final JdbcTemplate jdbcTemplate;

    public VectorStoreService(VectorStore tenantSafeVectorStore,
                              JdbcTemplate jdbcTemplate,
                              @Autowired(required = false) EsKeywordSearchService esKeywordSearchService) {
        this.tenantSafeVectorStore = tenantSafeVectorStore;
        this.jdbcTemplate = jdbcTemplate;
        this.esKeywordSearchService = esKeywordSearchService;
    }

    private static final String VECTOR_TABLE = "study_friends";

    /**
     * 添加文档到向量库
     *
     * @param documents  文档列表
     * @param documentId 关联的文档ID
     */
    public void addDocuments(List<Document> documents, Long documentId, Long tenantId) {
        if (documents == null || documents.isEmpty()) {
            log.warn("文档列表为空，跳过向量写入: documentId={}", documentId);
            return;
        }
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId不能为空");
        }

        // 为每个 Document 添加 documentId 到 metadata（用于后续按文档删除）
        documents.forEach(doc -> {
            doc.getMetadata().put("documentId", documentId.toString());
            doc.getMetadata().put("tenantId", tenantId.toString());
        });

        // 异步线程中 TenantContextHolder（ThreadLocal）为空，需显式注入，与 similaritySearchByDocument 保持一致
        fun.javierchen.jcaiagentbackend.common.TenantContextHolder.setTenantId(tenantId);
        try {
            tenantSafeVectorStore.add(documents);
        } finally {
            fun.javierchen.jcaiagentbackend.common.TenantContextHolder.clear();
        }
        if (esKeywordSearchService != null) {
            try {
                esKeywordSearchService.index(documents, documentId, tenantId);
            } catch (Exception e) {
                log.warn("ES 写入失败（不影响主流程）: documentId={}, error={}", documentId, e.getMessage());
            }
        } else {
            log.debug("ES 不可用，跳过关键词索引写入: documentId={}", documentId);
        }
        log.info("向量写入成功: documentId={}, chunkCount={}", documentId, documents.size());
    }

    /**
     * 根据 documentId 删除所有关联的向量
     * 使用直接 SQL 删除，更高效
     *
     * @param documentId 文档ID
     * @return 删除的向量数量
     */
    @Transactional
    public int deleteByDocumentId(Long documentId, Long tenantId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId不能为空");
        }
        String sql = """
                    DELETE FROM %s
                    WHERE tenant_id = ?
                    AND metadata->>'documentId' = ?
                """.formatted(VECTOR_TABLE);

        int deleted = jdbcTemplate.update(sql, tenantId, documentId.toString());
        if (deleted == 0) {
            String fallbackSql = """
                        DELETE FROM %s
                        WHERE metadata->>'documentId' = ?
                    """.formatted(VECTOR_TABLE);
            int fallbackDeleted = jdbcTemplate.update(fallbackSql, documentId.toString());
            if (fallbackDeleted > 0) {
                log.warn("向量删除使用回退策略（忽略 tenant_id），可能存在旧数据未迁移: documentId={}, count={}",
                        documentId, fallbackDeleted);
                deleted = fallbackDeleted;
            }
        }
        if (esKeywordSearchService != null) {
            try {
                esKeywordSearchService.deleteByDocumentId(documentId, tenantId);
            } catch (Exception e) {
                log.warn("ES 删除失败（不影响主流程）: documentId={}, error={}", documentId, e.getMessage());
            }
        } else {
            log.debug("ES 不可用，跳过关键词索引删除: documentId={}", documentId);
        }
        log.info("删除向量成功: documentId={}, count={}", documentId, deleted);
        return deleted;
    }

    /**
     * 根据 documentId 查询向量数量
     *
     * @param documentId 文档ID
     * @return 向量数量
     */
    public int countByDocumentId(Long documentId, Long tenantId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId不能为空");
        }
        String sql = """
                    SELECT COUNT(*) FROM %s
                    WHERE tenant_id = ?
                    AND metadata->>'documentId' = ?
                """.formatted(VECTOR_TABLE);

        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, tenantId, documentId.toString());
        int result = count != null ? count : 0;
        if (result == 0) {
            String fallbackSql = """
                        SELECT COUNT(*) FROM %s
                        WHERE metadata->>'documentId' = ?
                    """.formatted(VECTOR_TABLE);
            Integer fallbackCount = jdbcTemplate.queryForObject(fallbackSql, Integer.class, documentId.toString());
            result = fallbackCount != null ? fallbackCount : 0;
        }
        return result;
    }

    /**
     * 相似度搜索
     *
     * @param query 查询文本
     * @param topK  返回数量
     * @return 相似文档列表
     */
    public List<Document> similaritySearch(String query, int topK) {
        SearchRequest searchRequest = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .build();
        return tenantSafeVectorStore.similaritySearch(searchRequest);
    }

    /**
     * 带文档过滤的相似度搜索
     *
     * @param query      查询文本
     * @param topK       返回数量
     * @param documentId 限定文档ID
     * @return 相似文档列表
     */
    public List<Document> similaritySearchByDocument(String query, int topK, Long documentId, Long tenantId) {
        if (tenantId == null) {
            throw new IllegalArgumentException("tenantId不能为空");
        }
        Filter.Expression filter = VectorStoreFilterUtils.buildEqFilter("documentId", documentId.toString());

        SearchRequest searchRequest = SearchRequest.builder()
                .query(query)
                .topK(topK)
                .filterExpression(filter)
                .build();

        try {
            fun.javierchen.jcaiagentbackend.common.TenantContextHolder.setTenantId(tenantId);
            return tenantSafeVectorStore.similaritySearch(searchRequest);
        } finally {
            fun.javierchen.jcaiagentbackend.common.TenantContextHolder.clear();
        }
    }

    /**
     * 检查向量表是否存在
     */
    public boolean isVectorTableExists() {
        String sql = """
                    SELECT EXISTS (
                        SELECT FROM information_schema.tables
                        WHERE table_schema = 'public'
                        AND table_name = ?
                    )
                """;
        Boolean exists = jdbcTemplate.queryForObject(sql, Boolean.class, VECTOR_TABLE);
        return Boolean.TRUE.equals(exists);
    }
}

package fun.javierchen.jcaiagentbackend.rag.config;

import fun.javierchen.jcaiagentbackend.rag.application.ingestion.enrichment.KeywordEnricher;
import fun.javierchen.jcaiagentbackend.rag.application.ingestion.loader.StudyFriendDocumentLoader;
import jakarta.annotation.Resource;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SimpleVectorStore;
import org.springframework.ai.vectorstore.VectorStore;
import fun.javierchen.jcaiagentbackend.rag.vectorstore.TenantSafeVectorStore;
import fun.javierchen.jcaiagentbackend.rag.vectorstore.TenantVectorStore;
import tools.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.jdbc.core.JdbcTemplate;

import java.io.IOException;
import java.util.List;


@Configuration
@Slf4j
public class StudyFriendVectorStoreConfig {

    @Resource
    private StudyFriendDocumentLoader studyFriendDocumentLoader;

    @Resource
    private KeywordEnricher keywordEnricher;

    private String indexName = "study_friends";

//    @Bean
    @Deprecated
    VectorStore studyFriendVectorStore(EmbeddingModel dashscopeEmbeddingModel) {
        List<Document> documents = null;
        try {
            documents = studyFriendDocumentLoader.loadStudyPhotos();
        } catch (IOException e) {
            log.error("load photos error", e);
        }

        if (documents != null) {
            SimpleVectorStore vectorStore = SimpleVectorStore.builder(dashscopeEmbeddingModel)
                    .build();
            // 使用 AI 为文档增加元信息
            // documents = keywordEnricher.enrich(documents);
            vectorStore.doAdd(documents);
            return vectorStore;
        }
        return null;
    }

    /**
     * 底层 PGVector 存储（原始实现，直接操作 DB）
     * 使用 @Lazy 确保只在首次使用时初始化，避免启动时调用 Embedding API 导致启动慢
     */
    @Bean
    public TenantVectorStore studyFriendPGvectorStore(JdbcTemplate jdbcTemplate,
                                                      EmbeddingModel dashscopeEmbeddingModel,
                                                      ObjectMapper objectMapper) {
        log.info("初始化多租户 PGVector 存储: tableName={}", indexName);
        return new TenantVectorStore(jdbcTemplate, dashscopeEmbeddingModel, objectMapper, indexName);
    }

    /**
     * 租户安全向量存储（装饰器，自动注入 tenantId）
     * 所有业务代码应注入此 Bean，防止遗漏 tenantId 导致数据泄露
     */
    @Bean
    public VectorStore tenantSafeVectorStore(TenantVectorStore studyFriendPGvectorStore) {
        log.info("初始化租户安全向量存储装饰器");
        return new TenantSafeVectorStore(studyFriendPGvectorStore);
    }

}

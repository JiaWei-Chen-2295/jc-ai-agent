package fun.javierchen.jcaiagentbackend.rag.vectorstore;

import tools.jackson.databind.ObjectMapper;
import fun.javierchen.jcaiagentbackend.common.TenantContextHolder;
import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class TenantSafeVectorStoreTest {

    @AfterEach
    void cleanup() {
        TenantContextHolder.clear();
    }

    // ==================== add() 测试 ====================

    @Test
    void add_autoInjectsTenantIdFromContextHolder() {
        TenantVectorStore delegate = createMockDelegate();
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.setTenantId(42L);
        List<Document> docs = List.of(
                Document.builder().id("doc1").text("hello").metadata(new HashMap<>()).build()
        );

        store.add(docs);

        assertEquals("42", docs.get(0).getMetadata().get("tenantId"));
        verify(delegate).add(docs);
    }

    @Test
    void add_doesNotOverwriteExistingTenantId() {
        TenantVectorStore delegate = createMockDelegate();
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.setTenantId(42L);
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("tenantId", "99");
        List<Document> docs = List.of(
                Document.builder().id("doc1").text("hello").metadata(metadata).build()
        );

        store.add(docs);

        // 应保留原始值 99，不被覆盖为 42
        assertEquals("99", docs.get(0).getMetadata().get("tenantId"));
    }

    @Test
    void add_throwsWhenContextHolderEmpty() {
        TenantVectorStore delegate = createMockDelegate();
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.clear();
        List<Document> docs = List.of(
                Document.builder().id("doc1").text("hello").metadata(new HashMap<>()).build()
        );

        assertThrows(BusinessException.class, () -> store.add(docs));
        verify(delegate, never()).add(any());
    }

    @Test
    void add_handlesNullAndEmptyList() {
        TenantVectorStore delegate = createMockDelegate();
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        // null 不应抛异常
        assertDoesNotThrow(() -> store.add(null));
        // 空列表不应抛异常
        assertDoesNotThrow(() -> store.add(List.of()));
        verify(delegate, never()).add(any());
    }

    // ==================== similaritySearch() 测试 ====================

    @Test
    void search_autoInjectsTenantFilterWhenMissing() {
        TenantVectorStore delegate = createMockDelegate();
        when(delegate.similaritySearch(any())).thenReturn(List.of());
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.setTenantId(42L);
        SearchRequest request = SearchRequest.builder()
                .query("hello")
                .topK(5)
                .build();

        store.similaritySearch(request);

        // 验证 delegate 收到的 request 包含 tenantId filter
        verify(delegate).similaritySearch(argThat(req -> {
            Filter.Expression filter = req.getFilterExpression();
            return filter != null
                    && filter.type() == Filter.ExpressionType.EQ
                    && "tenantId".equals(((Filter.Key) filter.left()).key());
        }));
    }

    @Test
    void search_doesNotDuplicateExistingTenantFilter() {
        TenantVectorStore delegate = createMockDelegate();
        when(delegate.similaritySearch(any())).thenReturn(List.of());
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.setTenantId(42L);
        Filter.Expression existingFilter = new FilterExpressionBuilder().eq("tenantId", "99").build();
        SearchRequest request = SearchRequest.builder()
                .query("hello")
                .topK(5)
                .filterExpression(existingFilter)
                .build();

        store.similaritySearch(request);

        // 验证 delegate 收到的 request 的 filter 就是原来的（没有被 AND 包装）
        verify(delegate).similaritySearch(argThat(req -> {
            Filter.Expression filter = req.getFilterExpression();
            return filter == existingFilter; // 引用相同，未被修改
        }));
    }

    @Test
    void search_mergesTenantFilterWithExistingNonTenantFilter() {
        TenantVectorStore delegate = createMockDelegate();
        when(delegate.similaritySearch(any())).thenReturn(List.of());
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.setTenantId(42L);
        Filter.Expression docFilter = new FilterExpressionBuilder().eq("documentId", "100").build();
        SearchRequest request = SearchRequest.builder()
                .query("hello")
                .topK(5)
                .filterExpression(docFilter)
                .build();

        store.similaritySearch(request);

        // 验证 delegate 收到的 request 的 filter 是 AND(documentId=100, tenantId=42)
        verify(delegate).similaritySearch(argThat(req -> {
            Filter.Expression filter = req.getFilterExpression();
            return filter != null
                    && filter.type() == Filter.ExpressionType.AND;
        }));
    }

    @Test
    void search_throwsWhenNoTenantIdAnywhere() {
        TenantVectorStore delegate = createMockDelegate();
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.clear();
        SearchRequest request = SearchRequest.builder()
                .query("hello")
                .topK(5)
                .build();

        assertThrows(BusinessException.class, () -> store.similaritySearch(request));
        verify(delegate, never()).similaritySearch(any());
    }

    @Test
    void search_handlesNullRequest() {
        TenantVectorStore delegate = createMockDelegate();
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        List<Document> result = store.similaritySearch(null);
        assertTrue(result.isEmpty());
        verify(delegate, never()).similaritySearch(any());
    }

    // ==================== delete() 测试 ====================

    @Test
    void deleteByIdList_throwsWhenContextHolderEmpty() {
        TenantVectorStore delegate = createMockDelegate();
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.clear();
        assertThrows(BusinessException.class, () -> store.delete(List.of("id1")));
        verify(delegate, never()).delete(any(List.class));
    }

    @Test
    void deleteByIdList_passesThroughWhenContextHolderSet() {
        TenantVectorStore delegate = createMockDelegate();
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.setTenantId(42L);
        store.delete(List.of("id1"));
        verify(delegate).delete(List.of("id1"));
    }

    @Test
    void deleteByFilter_throwsWhenContextHolderEmpty() {
        TenantVectorStore delegate = createMockDelegate();
        TenantSafeVectorStore store = new TenantSafeVectorStore(delegate);

        TenantContextHolder.clear();
        Filter.Expression filter = new FilterExpressionBuilder().eq("documentId", "1").build();
        assertThrows(BusinessException.class, () -> store.delete(filter));
        verify(delegate, never()).delete(any(Filter.Expression.class));
    }

    // ==================== 辅助方法 ====================

    private TenantVectorStore createMockDelegate() {
        return mock(TenantVectorStore.class, invocation -> {
            // 默认行为：对 add/delete/similaritySearch 返回 null/空
            return null;
        });
    }
}

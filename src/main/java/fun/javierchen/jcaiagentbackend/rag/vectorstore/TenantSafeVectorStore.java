package fun.javierchen.jcaiagentbackend.rag.vectorstore;

import fun.javierchen.jcaiagentbackend.common.TenantContextHolder;
import fun.javierchen.jcaiagentbackend.common.ErrorCode;
import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;

import java.util.List;

/**
 * 租户安全向量存储装饰器
 * <p>
 * 在 TenantVectorStore 外层增加一道安全关卡：
 * - add() 时自动从 TenantContextHolder 注入 tenantId 到 Document metadata
 * - similaritySearch() 时自动注入 tenantId 到 FilterExpression
 * - delete() 时确保 TenantContextHolder 有值
 * <p>
 * 这样即使调用方忘记传 tenantId，也不会泄露全量数据。
 *
 * @author JavierChen
 */
@Slf4j
public class TenantSafeVectorStore implements VectorStore {

    private final TenantVectorStore delegate;

    public TenantSafeVectorStore(TenantVectorStore delegate) {
        this.delegate = delegate;
    }

    @Override
    public void add(List<Document> documents) {
        if (documents == null || documents.isEmpty()) {
            return;
        }
        Long tenantId = resolveTenantId();
        documents.forEach(doc -> {
            doc.getMetadata().putIfAbsent("tenantId", tenantId.toString());
        });
        delegate.add(documents);
    }

    @Override
    public void delete(List<String> idList) {
        ensureTenantContext();
        delegate.delete(idList);
    }

    @Override
    public void delete(Filter.Expression filterExpression) {
        ensureTenantContext();
        delegate.delete(filterExpression);
    }

    @Override
    public List<Document> similaritySearch(SearchRequest request) {
        if (request == null) {
            return List.of();
        }
        SearchRequest safeRequest = ensureTenantInSearchRequest(request);
        return delegate.similaritySearch(safeRequest);
    }

    // ==================== 内部方法 ====================

    /**
     * 确保 TenantContextHolder 有值
     */
    private void ensureTenantContext() {
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "租户未选择，请先选择租户");
        }
    }

    /**
     * 解析 tenantId，优先从 TenantContextHolder 获取
     */
    private Long resolveTenantId() {
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "租户未选择，请先选择租户");
        }
        return tenantId;
    }

    /**
     * 确保 SearchRequest 的 FilterExpression 包含 tenantId
     * 如果已包含则不重复注入，如果没有则从 TenantContextHolder 注入
     */
    private SearchRequest ensureTenantInSearchRequest(SearchRequest request) {
        // 检查 FilterExpression 里是否已有 tenantId
        Long existingTenantId = extractTenantIdFromExpression(request.getFilterExpression());
        if (existingTenantId != null) {
            return request; // 已有，不需要注入
        }

        // 从 TenantContextHolder 获取
        Long tenantId = TenantContextHolder.getTenantId();
        if (tenantId == null) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR, "租户未选择，请先选择租户");
        }

        // 构建安全的 tenantId filter 并合并到现有 expression
        Filter.Expression tenantFilter = new FilterExpressionBuilder()
                .eq("tenantId", tenantId.toString())
                .build();

        Filter.Expression existing = request.getFilterExpression();
        Filter.Expression merged;
        if (existing == null) {
            merged = tenantFilter;
        } else {
            merged = new Filter.Expression(Filter.ExpressionType.AND, existing, tenantFilter);
        }

        return SearchRequest.from(request)
                .filterExpression(merged)
                .build();
    }

    /**
     * 从 FilterExpression 中递归提取 tenantId
     */
    private Long extractTenantIdFromExpression(Filter.Expression expression) {
        if (expression == null) {
            return null;
        }
        if (expression.type() == Filter.ExpressionType.EQ
                && expression.left() instanceof Filter.Key key
                && expression.right() instanceof Filter.Value value
                && "tenantId".equals(key.key())
                && value.value() != null) {
            try {
                return Long.valueOf(String.valueOf(value.value()));
            } catch (NumberFormatException ignored) {
                return null;
            }
        }
        // 递归检查 AND/OR 组合表达式
        Long fromLeft = expression.left() instanceof Filter.Expression leftExpr
                ? extractTenantIdFromExpression(leftExpr) : null;
        if (fromLeft != null) {
            return fromLeft;
        }
        return expression.right() instanceof Filter.Expression rightExpr
                ? extractTenantIdFromExpression(rightExpr) : null;
    }
}

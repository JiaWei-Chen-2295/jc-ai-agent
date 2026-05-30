package fun.javierchen.jcaiagentbackend.rag.application.retrieval;

import fun.javierchen.jcaiagentbackend.app.AiClientFactory;
import fun.javierchen.jcaiagentbackend.app.AiScenes;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 查询重写器
 * 修改用户的提示词使其输出效果更好
 */
@Component
public class QueryRewriter {

    private final QueryTransformer queryTransformer;

    public QueryRewriter(AiClientFactory aiClientFactory) {
        queryTransformer = RewriteQueryTransformer.builder().chatClientBuilder(
                        aiClientFactory.builder(AiScenes.RAG_QUERY_REWRITE, null, Map.of())
                )
                .build();
    }

    public String rewrite(String prompt) {
        Query query = new Query(prompt);
        Query transformedQuery = queryTransformer.transform(query);
        return transformedQuery.text();
    }
}

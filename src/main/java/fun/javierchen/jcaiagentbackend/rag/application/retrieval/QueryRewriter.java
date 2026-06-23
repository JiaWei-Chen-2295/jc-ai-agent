package fun.javierchen.jcaiagentbackend.rag.application.retrieval;

import fun.javierchen.jcaiagentbackend.app.AiClientFactory;
import fun.javierchen.jcaiagentbackend.app.AiScenes;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.transformation.QueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class QueryRewriter {

    private final AiClientFactory aiClientFactory;
    private volatile QueryTransformer queryTransformer;

    public QueryRewriter(AiClientFactory aiClientFactory) {
        this.aiClientFactory = aiClientFactory;
    }

    private QueryTransformer getQueryTransformer() {
        if (queryTransformer == null) {
            synchronized (this) {
                if (queryTransformer == null) {
                    queryTransformer = RewriteQueryTransformer.builder()
                            .chatClientBuilder(aiClientFactory.builder(AiScenes.RAG_QUERY_REWRITE, null, Map.of()))
                            .build();
                }
            }
        }
        return queryTransformer;
    }

    public String rewrite(String prompt) {
        Query query = new Query(prompt);
        Query transformedQuery = getQueryTransformer().transform(query);
        return transformedQuery.text();
    }
}

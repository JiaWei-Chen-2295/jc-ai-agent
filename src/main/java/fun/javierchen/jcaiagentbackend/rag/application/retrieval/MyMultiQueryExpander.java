package fun.javierchen.jcaiagentbackend.rag.application.retrieval;

import fun.javierchen.jcaiagentbackend.app.AiClientFactory;
import fun.javierchen.jcaiagentbackend.app.AiScenes;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 多查询扩展
 */
@Component
public class MyMultiQueryExpander {

    private final ChatClient.Builder chatClientBuilder;

    public MyMultiQueryExpander(AiClientFactory aiClientFactory) {
        chatClientBuilder = aiClientFactory.builder(AiScenes.RAG_MULTI_QUERY_EXPAND, null, Map.of());
    }

    public List<Query> expand(Query singleQuery) {
        MultiQueryExpander multiQueryExpander = MultiQueryExpander.builder()
                .chatClientBuilder(chatClientBuilder)
                // 节省资源
                .numberOfQueries(5)
                // 保留原始语义
                .includeOriginal(true)
                .build();
        return multiQueryExpander.expand(singleQuery);
    }
}

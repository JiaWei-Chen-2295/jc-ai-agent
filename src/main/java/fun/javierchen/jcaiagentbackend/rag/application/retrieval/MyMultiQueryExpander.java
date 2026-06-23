package fun.javierchen.jcaiagentbackend.rag.application.retrieval;

import fun.javierchen.jcaiagentbackend.app.AiClientFactory;
import fun.javierchen.jcaiagentbackend.app.AiScenes;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.rag.Query;
import org.springframework.ai.rag.preretrieval.query.expansion.MultiQueryExpander;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class MyMultiQueryExpander {

    private final AiClientFactory aiClientFactory;
    private volatile ChatClient.Builder chatClientBuilder;

    public MyMultiQueryExpander(AiClientFactory aiClientFactory) {
        this.aiClientFactory = aiClientFactory;
    }

    private ChatClient.Builder getChatClientBuilder() {
        if (chatClientBuilder == null) {
            synchronized (this) {
                if (chatClientBuilder == null) {
                    chatClientBuilder = aiClientFactory.builder(AiScenes.RAG_MULTI_QUERY_EXPAND, null, Map.of());
                }
            }
        }
        return chatClientBuilder;
    }

    public List<Query> expand(Query singleQuery) {
        MultiQueryExpander multiQueryExpander = MultiQueryExpander.builder()
                .chatClientBuilder(getChatClientBuilder())
                .numberOfQueries(5)
                .includeOriginal(true)
                .build();
        return multiQueryExpander.expand(singleQuery);
    }
}

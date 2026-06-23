package fun.javierchen.jcaiagentbackend.rag.config;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import fun.javierchen.jcaiagentbackend.app.OpenAiCompatibleEndpoints;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingModel;
import org.springframework.ai.openai.OpenAiEmbeddingOptions;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

@Configuration
public class DashScopeEmbeddingConfig {

    @Value("${jc-ai-agent.embedding.base-url:https://dashscope.aliyuncs.com/compatible-mode}")
    private String baseUrl;

    @Value("${jc-ai-agent.embedding.api-key:${JC_AI_AGENT_API_KEY:}}")
    private String apiKey;

    @Value("${jc-ai-agent.embedding.model:text-embedding-v2}")
    private String model;

    @Bean
    public EmbeddingModel dashscopeEmbeddingModel() {
        String resolvedBaseUrl = OpenAiCompatibleEndpoints.resolveBaseUrl(baseUrl, null);

        OpenAIClient client = OpenAIOkHttpClient.builder()
                .baseUrl(resolvedBaseUrl)
                .apiKey(apiKey)
                .timeout(Duration.ofSeconds(60))
                .build();

        OpenAiEmbeddingOptions options = OpenAiEmbeddingOptions.builder()
                .model(model)
                .build();

        return OpenAiEmbeddingModel.builder()
                .openAiClient(client)
                .options(options)
                .build();
    }
}

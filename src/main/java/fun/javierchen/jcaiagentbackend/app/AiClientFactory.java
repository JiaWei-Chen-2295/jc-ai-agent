package fun.javierchen.jcaiagentbackend.app;

import com.alibaba.cloud.ai.dashscope.chat.DashScopeChatOptions;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AiClientFactory {

    private final ChatModelRegistry chatModelRegistry;
    private final AiModelCatalog aiModelCatalog;
    private final PromptTemplateService promptTemplateService;

    public ChatClient chatClient(String sceneKey) {
        return builder(sceneKey, null, Map.of()).build();
    }

    public ChatClient chatClient(String sceneKey, Map<String, Object> promptParams) {
        return builder(sceneKey, null, promptParams).build();
    }

    public ChatClient.Builder builder(String sceneKey, String modelOverride, Map<String, Object> promptParams) {
        AiRuntimeProperties.SceneProperties scene = aiModelCatalog.requireScene(sceneKey);
        String modelId = aiModelCatalog.resolveSceneModelId(sceneKey, modelOverride);
        AiModelDefinition model = aiModelCatalog.requireEnabledModel(modelId);
        ChatClient.Builder builder = ChatClient.builder(chatModelRegistry.resolve(modelId))
                .defaultOptions(buildOptions(model, scene));
        if (StringUtils.hasText(scene.getSystemPrompt())) {
            builder.defaultSystem(promptTemplateService.render(scene.getSystemPrompt(), promptParams));
        }
        return builder;
    }

    public ChatModel chatModel(String sceneKey) {
        String modelId = aiModelCatalog.resolveSceneModelId(sceneKey, null);
        AiModelDefinition model = aiModelCatalog.requireEnabledModel(modelId);
        AiRuntimeProperties.SceneProperties scene = aiModelCatalog.requireScene(sceneKey);
        return new SceneOptionsChatModel(chatModelRegistry.resolve(modelId), buildOptions(model, scene));
    }

    public String renderUserPrompt(String sceneKey, Map<String, Object> promptParams) {
        AiRuntimeProperties.SceneProperties scene = aiModelCatalog.requireScene(sceneKey);
        return promptTemplateService.render(scene.getUserPrompt(), promptParams);
    }

    public String renderPromptTemplate(String promptLocation, Map<String, Object> promptParams) {
        return promptTemplateService.render(promptLocation, promptParams);
    }

    private ChatOptions buildOptions(AiModelDefinition model,
                                     AiRuntimeProperties.SceneProperties scene) {
        Double temperature = scene.getTemperature() != null ? scene.getTemperature() : model.temperature();
        Integer maxTokens = scene.getMaxTokens() != null ? scene.getMaxTokens() : model.maxTokens();
        if ("dashscope".equalsIgnoreCase(model.provider())) {
            var builder = DashScopeChatOptions.builder()
                    .withModel(model.modelName());
            if (temperature != null) {
                builder.withTemperature(temperature);
            }
            if (maxTokens != null) {
                builder.withMaxToken(maxTokens);
            }
            return builder.build();
        }

        OpenAiChatOptions.Builder builder = OpenAiChatOptions.builder()
                .model(model.modelName());
        if (temperature != null) {
            builder.temperature(temperature);
        }
        if (maxTokens != null) {
            builder.maxTokens(maxTokens);
        }
        return builder.build();
    }

    private record SceneOptionsChatModel(ChatModel delegate, ChatOptions defaultOptions) implements ChatModel {

        @Override
        public ChatResponse call(Prompt prompt) {
            return delegate.call(withDefaultOptions(prompt));
        }

        @Override
        public Flux<ChatResponse> stream(Prompt prompt) {
            return delegate.stream(withDefaultOptions(prompt));
        }

        @Override
        public ChatOptions getDefaultOptions() {
            return defaultOptions;
        }

        private Prompt withDefaultOptions(Prompt prompt) {
            if (prompt == null || prompt.getOptions() != null) {
                return prompt;
            }
            return new Prompt(prompt.getInstructions(), defaultOptions);
        }
    }
}

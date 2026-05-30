package fun.javierchen.jcaiagentbackend.app;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.Map;

@Data
@Component
@ConfigurationProperties(prefix = "jc-ai-agent.ai")
public class AiRuntimeProperties {

    private String defaultModelId = ChatModelRegistry.DEFAULT_MODEL_ID;

    private String catalogSource = "hybrid";

    private Map<String, ModelProperties> models = new LinkedHashMap<>();

    private Map<String, SceneProperties> scenes = new LinkedHashMap<>();

    @Data
    public static class ModelProperties {
        private String provider = "dashscope";
        private String modelName;
        private String displayName;
        private String baseUrl;
        private String completionsPath;
        private String apiKeyEnv;
        private Double temperature;
        private Integer maxTokens;
        private String description;
        private String iconUrl;
        private Boolean enabled = Boolean.TRUE;
        private Integer sortOrder = 0;
    }

    @Data
    public static class SceneProperties {
        private String modelId;
        private String systemPrompt;
        private String userPrompt;
        private Double temperature;
        private Integer maxTokens;
    }
}

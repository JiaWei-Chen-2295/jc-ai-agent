package fun.javierchen.jcaiagentbackend.app;

import com.openai.client.OpenAIClient;
import com.openai.client.okhttp.OpenAIOkHttpClient;
import fun.javierchen.jcaiagentbackend.common.ErrorCode;
import fun.javierchen.jcaiagentbackend.config.ApiKeyEncryptor;
import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import io.micrometer.observation.ObservationRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 模型注册中心：根据 modelId 解析并返回对应的 {@link ChatModel} 实例。
 *
 * <p>所有模型（含 DashScope）统一通过 OpenAI 兼容端点创建 {@link OpenAiChatModel}，
 * DashScope 使用 {@code https://dashscope.aliyuncs.com/compatible-mode}。</p>
 *
 * 解析结果缓存在内存中；配置热更新后由事件监听清理对应缓存。
 */
@Slf4j
@Component
public class ChatModelRegistry {

    /** 当用户未指定模型时使用的默认模型 ID */
    public static final String DEFAULT_MODEL_ID = "qwen3-max";

    private final AiModelCatalog aiModelCatalog;
    private final ObservationRegistry observationRegistry;
    private final ApiKeyEncryptor apiKeyEncryptor;

    /** modelId -> ChatModel 实例缓存（线程安全） */
    private final ConcurrentHashMap<String, ChatModel> modelCache = new ConcurrentHashMap<>();

    public ChatModelRegistry(
            AiModelCatalog aiModelCatalog,
            ObservationRegistry observationRegistry,
            ApiKeyEncryptor apiKeyEncryptor) {
        this.aiModelCatalog = aiModelCatalog;
        this.observationRegistry = observationRegistry;
        this.apiKeyEncryptor = apiKeyEncryptor;
    }

    /**
     * 根据 modelId 返回对应的 {@link ChatModel}。
     *
     * @param modelId 模型业务 ID，为空时使用默认模型
     * @throws BusinessException 模型未启用或不存在时
     */
    public ChatModel resolve(String modelId) {
        String id = StringUtils.hasText(modelId) ? modelId : aiModelCatalog.defaultModelId();
        return modelCache.computeIfAbsent(id, this::createChatModel);
    }

    /**
     * 清除指定模型的缓存（管理员更新模型配置后调用）
     */
    public void evict(String modelId) {
        modelCache.remove(modelId);
        log.info("ChatModelRegistry: evicted model cache for '{}'", modelId);
    }

    /**
     * 清除所有缓存
     */
    public void evictAll() {
        modelCache.clear();
        log.info("ChatModelRegistry: cleared all model cache");
    }

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private ChatModel createChatModel(String modelId) {
        AiModelDefinition config = aiModelCatalog.requireEnabledModel(modelId);

        if (!StringUtils.hasText(config.baseUrl())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "模型缺少 base_url: " + modelId);
        }
        String apiKey = resolveApiKey(config);
        if (!StringUtils.hasText(apiKey)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "模型缺少 API Key: " + modelId);
        }

        String baseUrl = OpenAiCompatibleEndpoints.resolveBaseUrl(
                config.baseUrl(), config.completionsPath());

        OpenAIClient openAiClient = OpenAIOkHttpClient.builder()
                .baseUrl(baseUrl)
                .apiKey(apiKey)
                .timeout(Duration.ofSeconds(60))
                .build();

        double temperature = config.temperature() != null
                ? config.temperature()
                : 0.7;

        OpenAiChatOptions.Builder optionsBuilder = OpenAiChatOptions.builder()
                .model(config.modelName())
                .temperature(temperature);

        if (config.maxTokens() != null) {
            optionsBuilder.maxTokens(config.maxTokens());
        }

        OpenAiChatOptions options = optionsBuilder.build();

        log.info("ChatModelRegistry: creating model '{}' provider='{}' baseUrl='{}' completionsPath='{}'",
                modelId, config.provider(), baseUrl, config.completionsPath());
        return OpenAiChatModel.builder()
                .openAiClient(openAiClient)
                .openAiClientAsync(openAiClient.async())
                .options(options)
                .observationRegistry(observationRegistry)
                .build();
    }

    private String resolveApiKey(AiModelDefinition config) {
        if (StringUtils.hasText(config.apiKeyEnv())) {
            String envValue = System.getenv(config.apiKeyEnv());
            if (StringUtils.hasText(envValue)) {
                return envValue;
            }
            String propertyValue = System.getProperty(config.apiKeyEnv());
            if (StringUtils.hasText(propertyValue)) {
                return propertyValue;
            }
        }
        if (StringUtils.hasText(config.apiKeyEnc())) {
            return apiKeyEncryptor.decrypt(config.apiKeyEnc());
        }
        return null;
    }
}

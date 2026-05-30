package fun.javierchen.jcaiagentbackend.app;

import fun.javierchen.jcaiagentbackend.common.ErrorCode;
import fun.javierchen.jcaiagentbackend.config.ApiKeyEncryptor;
import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import io.micrometer.observation.ObservationRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.openai.OpenAiChatModel;
import org.springframework.ai.openai.OpenAiChatOptions;
import org.springframework.ai.openai.api.OpenAiApi;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 模型注册中心：根据 modelId 解析并返回对应的 {@link ChatModel} 实例。
 *
 * <ul>
 *   <li>DashScope 原生模型 —— 直接返回 Spring Boot 自动装配的 {@code dashscopeChatModel} Bean</li>
 *   <li>OpenAI 兼容模型（DeepSeek / GPT / Kimi / GLM 等）—— 根据合并后的运行时目录动态创建 {@link OpenAiChatModel}</li>
 * </ul>
 *
 * 解析结果缓存在内存中；配置热更新后由事件监听清理对应缓存。
 */
@Slf4j
@Component
public class ChatModelRegistry {

    /** 当用户未指定模型时使用的默认模型 ID */
    public static final String DEFAULT_MODEL_ID = "qwen3-max";

    private final ChatModel dashscopeChatModel;
    private final AiModelCatalog aiModelCatalog;
    private final ObservationRegistry observationRegistry;
    private final ApiKeyEncryptor apiKeyEncryptor;

    /** modelId -> ChatModel 实例缓存（线程安全） */
    private final ConcurrentHashMap<String, ChatModel> modelCache = new ConcurrentHashMap<>();

    /** Spring AI OpenAiApi 默认的 completionsPath */
    private static final String DEFAULT_COMPLETIONS_PATH = "/v1/chat/completions";

    public ChatModelRegistry(
            @Qualifier("dashScopeChatModel") ChatModel dashscopeChatModel,
            AiModelCatalog aiModelCatalog,
            ObservationRegistry observationRegistry,
            ApiKeyEncryptor apiKeyEncryptor) {
        this.dashscopeChatModel = dashscopeChatModel;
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

        if ("dashscope".equalsIgnoreCase(config.provider())) {
            // DashScope 原生：直接复用自动装配实例，API Key 由 application.yml 管理
            log.debug("ChatModelRegistry: resolving '{}' → native DashScope model", modelId);
            return dashscopeChatModel;
        }

        // OpenAI 兼容提供商：动态创建 OpenAiChatModel
        return createOpenAiCompatibleModel(modelId, config);
    }

    private ChatModel createOpenAiCompatibleModel(String modelId, AiModelDefinition config) {
        if (!StringUtils.hasText(config.baseUrl())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "OpenAI 兼容模型缺少 base_url: " + modelId);
        }
        String apiKey = resolveApiKey(config);
        if (!StringUtils.hasText(apiKey)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "OpenAI 兼容模型缺少 API Key: " + modelId);
        }

        // 根据官方文档，使用 OpenAiApi.builder() 构建
        // baseUrl 不含版本路径（如 https://api.deepseek.com）
        // completionsPath 默认 /v1/chat/completions，智谱等非标准提供商可自定义（如 /v4/chat/completions）
        // 参考：https://docs.spring.io/spring-ai/reference/api/chat/openai-chat.html
        String completionsPath = StringUtils.hasText(config.completionsPath())
                ? config.completionsPath()
                : DEFAULT_COMPLETIONS_PATH;

        OpenAiApi openAiApi = OpenAiApi.builder()
                .baseUrl(config.baseUrl())
                .apiKey(apiKey)
                .completionsPath(completionsPath)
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

        log.info("ChatModelRegistry: creating OpenAI-compatible model '{}' provider='{}' baseUrl='{}' completionsPath='{}'",
                modelId, config.provider(), config.baseUrl(), completionsPath);
        return OpenAiChatModel.builder()
                .openAiApi(openAiApi)
                .defaultOptions(options)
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

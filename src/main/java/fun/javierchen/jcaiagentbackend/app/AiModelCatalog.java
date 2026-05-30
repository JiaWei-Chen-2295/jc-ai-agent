package fun.javierchen.jcaiagentbackend.app;

import fun.javierchen.jcaiagentbackend.common.ErrorCode;
import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import fun.javierchen.jcaiagentbackend.model.entity.AiModelConfig;
import fun.javierchen.jcaiagentbackend.repository.AiModelConfigRepository;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

@Slf4j
@Component
public class AiModelCatalog {

    private static final String SOURCE_YAML = "yaml";
    private static final String SOURCE_DB = "db";
    private static final String SOURCE_HYBRID = "hybrid";

    private final AiRuntimeProperties properties;
    private final AiModelConfigRepository repository;
    private final AtomicReference<ModelCatalogSnapshot> snapshot = new AtomicReference<>();

    @Autowired
    public AiModelCatalog(AiRuntimeProperties properties, AiModelConfigRepository repository) {
        this.properties = properties;
        this.repository = repository;
        this.snapshot.set(buildSnapshot());
    }

    AiModelCatalog(AiRuntimeProperties properties) {
        this(properties, null);
    }

    @PostConstruct
    void validate() {
        refresh("startup");
        validateSnapshot(snapshot.get());
    }

    public ModelCatalogSnapshot refresh(String reason) {
        ModelCatalogSnapshot next = buildSnapshot();
        validateSnapshot(next);
        snapshot.set(next);
        log.info("AI model catalog refreshed: reason={}, source={}, total={}, public={}",
                reason,
                catalogSource(),
                next.adminModels().size(),
                next.publicModels().size());
        return next;
    }

    public String defaultModelId() {
        return StringUtils.hasText(properties.getDefaultModelId())
                ? properties.getDefaultModelId()
                : ChatModelRegistry.DEFAULT_MODEL_ID;
    }

    public AiModelDefinition requireEnabledModel(String modelId) {
        String resolvedModelId = StringUtils.hasText(modelId) ? modelId : defaultModelId();
        AiModelDefinition model = snapshot.get().modelsById().get(resolvedModelId);
        if (model == null || !model.enabled()) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "模型不可用或未启用: " + resolvedModelId);
        }
        return model;
    }

    public AiModelDefinition requireModel(String modelId) {
        AiModelDefinition model = snapshot.get().modelsById().get(modelId);
        if (model == null) {
            throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "模型不存在: " + modelId);
        }
        return model;
    }

    public AiRuntimeProperties.SceneProperties requireScene(String sceneKey) {
        AiRuntimeProperties.SceneProperties scene = properties.getScenes().get(sceneKey);
        if (scene == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "AI 场景未配置: " + sceneKey);
        }
        return scene;
    }

    public String resolveRequestedModelId(String modelId) {
        String resolvedModelId = StringUtils.hasText(modelId) ? modelId : defaultModelId();
        requireEnabledModel(resolvedModelId);
        return resolvedModelId;
    }

    public String resolveSceneModelId(String sceneKey, String modelOverride) {
        if (StringUtils.hasText(modelOverride)) {
            return resolveRequestedModelId(modelOverride);
        }
        AiRuntimeProperties.SceneProperties scene = requireScene(sceneKey);
        return resolveRequestedModelId(scene.getModelId());
    }

    public List<ModelView> listModels(boolean includeDisabled) {
        List<AiModelDefinition> models = includeDisabled
                ? snapshot.get().adminModels()
                : snapshot.get().publicModels();
        return models.stream().map(this::toView).toList();
    }

    public Optional<ModelView> findModelView(String modelId) {
        AiModelDefinition model = snapshot.get().modelsById().get(modelId);
        if (model == null) {
            return Optional.empty();
        }
        return Optional.of(toView(model));
    }

    private ModelCatalogSnapshot buildSnapshot() {
        Map<String, AiModelDefinition> merged = new LinkedHashMap<>();
        String source = catalogSource();
        if (!SOURCE_DB.equals(source)) {
            yamlModels().forEach(model -> merged.put(model.modelId(), model));
        }
        if (!SOURCE_YAML.equals(source) && repository != null) {
            dbModels().forEach(model -> merged.put(model.modelId(), model));
        }

        List<AiModelDefinition> adminModels = merged.values().stream()
                .sorted(modelComparator())
                .toList();
        List<AiModelDefinition> publicModels = adminModels.stream()
                .filter(AiModelDefinition::enabled)
                .toList();
        return new ModelCatalogSnapshot(Map.copyOf(merged), publicModels, adminModels, Instant.now());
    }

    private List<AiModelDefinition> yamlModels() {
        return properties.getModels().entrySet().stream()
                .map(entry -> fromYaml(entry.getKey(), entry.getValue()))
                .toList();
    }

    private List<AiModelDefinition> dbModels() {
        return repository.findAllByOrderBySortOrderAsc().stream()
                .map(this::fromDb)
                .toList();
    }

    private AiModelDefinition fromYaml(String modelId, AiRuntimeProperties.ModelProperties model) {
        return new AiModelDefinition(
                null,
                AiModelDefinition.SOURCE_YAML,
                modelId,
                model.getProvider(),
                model.getModelName(),
                StringUtils.hasText(model.getDisplayName()) ? model.getDisplayName() : modelId,
                model.getBaseUrl(),
                model.getCompletionsPath(),
                model.getApiKeyEnv(),
                null,
                model.getTemperature(),
                model.getMaxTokens(),
                model.getDescription(),
                model.getIconUrl(),
                Boolean.TRUE.equals(model.getEnabled()),
                model.getSortOrder() == null ? 0 : model.getSortOrder()
        );
    }

    private AiModelDefinition fromDb(AiModelConfig model) {
        String modelId = model.getModelId();
        BigDecimal temperature = model.getTemperature();
        return new AiModelDefinition(
                model.getId(),
                AiModelDefinition.SOURCE_DB,
                modelId,
                model.getProvider(),
                model.getModelName(),
                StringUtils.hasText(model.getDisplayName()) ? model.getDisplayName() : modelId,
                model.getBaseUrl(),
                model.getCompletionsPath(),
                model.getApiKeyEnv(),
                model.getApiKeyEnc(),
                temperature == null ? null : temperature.doubleValue(),
                model.getMaxTokens(),
                model.getDescription(),
                model.getIconUrl(),
                Boolean.TRUE.equals(model.getEnabled()),
                model.getSortOrder() == null ? 0 : model.getSortOrder()
        );
    }

    private Comparator<AiModelDefinition> modelComparator() {
        return Comparator.comparingInt(AiModelDefinition::sortOrder)
                .thenComparing(AiModelDefinition::modelId);
    }

    private void validateSnapshot(ModelCatalogSnapshot current) {
        if (current.modelsById().isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "AI 模型目录不能为空");
        }
        List<String> errors = new ArrayList<>();
        for (AiModelDefinition model : current.adminModels()) {
            validateModel(model, errors);
        }
        if (!errors.isEmpty()) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, String.join("; ", errors));
        }
    }

    private void validateModel(AiModelDefinition model, List<String> errors) {
        if (!StringUtils.hasText(model.modelId())) {
            errors.add("模型缺少 modelId");
        }
        if (!StringUtils.hasText(model.modelName())) {
            errors.add("模型缺少 model-name: " + model.modelId());
        }
        if (model.enabled() && !"dashscope".equalsIgnoreCase(model.provider())) {
            if (!StringUtils.hasText(model.baseUrl())) {
                errors.add("OpenAI 兼容模型缺少 base-url: " + model.modelId());
            }
            if (!StringUtils.hasText(model.apiKeyEnv()) && !StringUtils.hasText(model.apiKeyEnc())) {
                errors.add("OpenAI 兼容模型缺少 API Key 来源: " + model.modelId());
            }
        }
    }

    private String catalogSource() {
        String source = properties.getCatalogSource();
        if (!StringUtils.hasText(source)) {
            return SOURCE_HYBRID;
        }
        String normalized = source.trim().toLowerCase();
        if (!SOURCE_YAML.equals(normalized) && !SOURCE_DB.equals(normalized) && !SOURCE_HYBRID.equals(normalized)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "jc-ai-agent.ai.catalog-source 仅支持 yaml/db/hybrid: " + source);
        }
        return normalized;
    }

    private ModelView toView(AiModelDefinition model) {
        return new ModelView(
                model.id(),
                model.source(),
                model.modelId(),
                model.provider(),
                model.modelName(),
                model.displayName(),
                model.baseUrl(),
                model.completionsPath(),
                model.apiKeyEnv(),
                model.apiKeyEnc(),
                model.description(),
                model.iconUrl(),
                model.enabled(),
                model.sortOrder()
        );
    }

    public record ModelView(
            Long id,
            String source,
            String modelId,
            String provider,
            String modelName,
            String displayName,
            String baseUrl,
            String completionsPath,
            String apiKeyEnv,
            String apiKeyEnc,
            String description,
            String iconUrl,
            Boolean enabled,
            Integer sortOrder
    ) {
    }
}

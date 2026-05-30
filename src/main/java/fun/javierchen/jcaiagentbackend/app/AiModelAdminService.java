package fun.javierchen.jcaiagentbackend.app;

import fun.javierchen.jcaiagentbackend.common.ErrorCode;
import fun.javierchen.jcaiagentbackend.config.ApiKeyEncryptor;
import fun.javierchen.jcaiagentbackend.controller.dto.AiModelConfigRequest;
import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import fun.javierchen.jcaiagentbackend.model.entity.AiModelConfig;
import fun.javierchen.jcaiagentbackend.repository.AiModelConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class AiModelAdminService {

    private final AiModelConfigRepository repository;
    private final ApiKeyEncryptor apiKeyEncryptor;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public AiModelConfig create(AiModelConfigRequest req) {
        validateRequired(req);
        repository.findByModelId(req.getModelId()).ifPresent(existing -> {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "DB 模型已存在: " + existing.getModelId());
        });
        AiModelConfig model = new AiModelConfig();
        applyRequest(model, req, true);
        AiModelConfig saved = repository.save(model);
        publishChanged(saved.getModelId(), "create");
        return saved;
    }

    @Transactional
    public AiModelConfig update(Long id, AiModelConfigRequest req) {
        AiModelConfig model = requireDbModel(id);
        validateRequired(req);
        if (!model.getModelId().equals(req.getModelId())) {
            repository.findByModelId(req.getModelId()).ifPresent(existing -> {
                throw new BusinessException(ErrorCode.OPERATION_ERROR, "DB 模型已存在: " + existing.getModelId());
            });
        }
        String oldModelId = model.getModelId();
        applyRequest(model, req, false);
        AiModelConfig saved = repository.save(model);
        publishChanged(oldModelId.equals(saved.getModelId()) ? saved.getModelId() : null, "update");
        return saved;
    }

    @Transactional
    public AiModelConfig toggle(Long id) {
        AiModelConfig model = requireDbModel(id);
        model.setEnabled(!Boolean.TRUE.equals(model.getEnabled()));
        AiModelConfig saved = repository.save(model);
        publishChanged(saved.getModelId(), "toggle");
        return saved;
    }

    @Transactional
    public void delete(Long id) {
        AiModelConfig model = requireDbModel(id);
        String modelId = model.getModelId();
        repository.delete(model);
        publishChanged(modelId, "delete");
    }

    public AiModelConfig requireDbModel(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND_ERROR, "DB 模型不存在: " + id));
    }

    private void applyRequest(AiModelConfig model, AiModelConfigRequest req, boolean create) {
        model.setProvider(req.getProvider().trim());
        model.setModelId(req.getModelId().trim());
        model.setModelName(req.getModelName().trim());
        model.setDisplayName(req.getDisplayName().trim());
        model.setBaseUrl(trimToNull(req.getBaseUrl()));
        model.setCompletionsPath(trimToNull(req.getCompletionsPath()));
        model.setApiKeyEnv(trimToNull(req.getApiKeyEnv()));
        model.setMaxTokens(req.getMaxTokens());
        model.setTemperature(req.getTemperature());
        model.setDescription(trimToNull(req.getDescription()));
        model.setIconUrl(trimToNull(req.getIconUrl()));
        model.setEnabled(req.getEnabled() == null || req.getEnabled());
        model.setSortOrder(req.getSortOrder() == null ? 0 : req.getSortOrder());
        if (StringUtils.hasText(req.getApiKeyPlain())) {
            model.setApiKeyEnc(apiKeyEncryptor.encrypt(req.getApiKeyPlain()));
        }
        validateRuntimeConfig(model, create);
    }

    private void validateRequired(AiModelConfigRequest req) {
        if (req == null
                || !StringUtils.hasText(req.getProvider())
                || !StringUtils.hasText(req.getModelId())
                || !StringUtils.hasText(req.getModelName())
                || !StringUtils.hasText(req.getDisplayName())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "provider/modelId/modelName/displayName 不能为空");
        }
        BigDecimal temperature = req.getTemperature();
        if (temperature != null && (temperature.compareTo(BigDecimal.ZERO) < 0
                || temperature.compareTo(BigDecimal.ONE) > 0)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "temperature 必须在 0.0 ~ 1.0 之间");
        }
    }

    private void validateRuntimeConfig(AiModelConfig model, boolean create) {
        if (!Boolean.TRUE.equals(model.getEnabled()) || "dashscope".equalsIgnoreCase(model.getProvider())) {
            return;
        }
        if (!StringUtils.hasText(model.getBaseUrl())) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "OpenAI 兼容模型缺少 baseUrl: " + model.getModelId());
        }
        if (!StringUtils.hasText(model.getApiKeyEnv()) && !StringUtils.hasText(model.getApiKeyEnc())) {
            String hint = create ? "创建时 apiKeyPlain 或 apiKeyEnv 必填" : "apiKeyPlain/apiKeyEnv/apiKeyEnc 不能同时为空";
            throw new BusinessException(ErrorCode.PARAMS_ERROR,
                    "OpenAI 兼容模型缺少 API Key 来源: " + model.getModelId() + "，" + hint);
        }
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private void publishChanged(String modelId, String action) {
        eventPublisher.publishEvent(new AiModelCatalogChangedEvent(modelId, modelId == null, action));
    }
}

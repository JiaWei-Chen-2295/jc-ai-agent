package fun.javierchen.jcaiagentbackend.app;

import fun.javierchen.jcaiagentbackend.config.ApiKeyEncryptor;
import fun.javierchen.jcaiagentbackend.controller.dto.AiModelConfigRequest;
import fun.javierchen.jcaiagentbackend.model.entity.AiModelConfig;
import fun.javierchen.jcaiagentbackend.repository.AiModelConfigRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiModelAdminServiceTest {

    private final AiModelConfigRepository repository = mock(AiModelConfigRepository.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final ApiKeyEncryptor apiKeyEncryptor = new ApiKeyEncryptor("unit-test-secret");
    private final AiModelAdminService service = new AiModelAdminService(repository, apiKeyEncryptor, eventPublisher);

    @Test
    void create_encryptsPlainApiKeyAndPublishesChangeEvent() {
        AiModelConfigRequest req = request("deepseek-chat");
        req.setApiKeyPlain("sk-test-123456");
        when(repository.findByModelId("deepseek-chat")).thenReturn(Optional.empty());
        when(repository.save(any(AiModelConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AiModelConfig saved = service.create(req);

        assertEquals("deepseek-chat", saved.getModelId());
        assertNotNull(saved.getApiKeyEnc());
        assertEquals("sk-test-123456", apiKeyEncryptor.decrypt(saved.getApiKeyEnc()));
        ArgumentCaptor<AiModelCatalogChangedEvent> eventCaptor =
                ArgumentCaptor.forClass(AiModelCatalogChangedEvent.class);
        verify(eventPublisher).publishEvent(eventCaptor.capture());
        assertEquals("deepseek-chat", eventCaptor.getValue().modelId());
        assertFalse(eventCaptor.getValue().evictAll());
    }

    @Test
    void update_preservesEncryptedApiKeyWhenPlainKeyIsBlank() {
        AiModelConfig existing = dbModel("deepseek-chat");
        existing.setApiKeyEnc(apiKeyEncryptor.encrypt("sk-old-123456"));
        AiModelConfigRequest req = request("deepseek-chat");
        req.setApiKeyPlain(null);
        when(repository.findById(1L)).thenReturn(Optional.of(existing));
        when(repository.save(any(AiModelConfig.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AiModelConfig saved = service.update(1L, req);

        assertEquals("sk-old-123456", apiKeyEncryptor.decrypt(saved.getApiKeyEnc()));
        verify(eventPublisher).publishEvent(any(AiModelCatalogChangedEvent.class));
    }

    private AiModelConfigRequest request(String modelId) {
        AiModelConfigRequest req = new AiModelConfigRequest();
        req.setProvider("deepseek");
        req.setModelId(modelId);
        req.setModelName(modelId);
        req.setDisplayName("DeepSeek Chat");
        req.setBaseUrl("https://api.deepseek.com");
        req.setTemperature(BigDecimal.valueOf(0.7));
        req.setEnabled(true);
        req.setSortOrder(2);
        return req;
    }

    private AiModelConfig dbModel(String modelId) {
        AiModelConfig model = new AiModelConfig();
        model.setId(1L);
        model.setProvider("deepseek");
        model.setModelId(modelId);
        model.setModelName(modelId);
        model.setDisplayName("DeepSeek Chat");
        model.setBaseUrl("https://api.deepseek.com");
        model.setEnabled(true);
        model.setSortOrder(2);
        return model;
    }
}

package fun.javierchen.jcaiagentbackend.app;

import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import fun.javierchen.jcaiagentbackend.model.entity.AiModelConfig;
import fun.javierchen.jcaiagentbackend.repository.AiModelConfigRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiModelCatalogTest {

    @Test
    void validate_acceptsConfiguredDefaultModelAndScene() {
        AiModelCatalog catalog = new AiModelCatalog(properties());

        assertDoesNotThrow(catalog::validate);
        assertEquals("qwen3-max", catalog.defaultModelId());
        assertEquals("qwen3-max", catalog.resolveSceneModelId(AiScenes.STUDY_FRIEND_CHAT, null));
        assertEquals(1, catalog.listModels(false).size());
    }

    @Test
    void resolveRequestedModelId_rejectsDisabledModel() {
        AiModelCatalog catalog = new AiModelCatalog(properties());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> catalog.resolveRequestedModelId("disabled-model"));
        assertTrue(ex.getMessage().contains("disabled-model"));
    }

    @Test
    void requireScene_rejectsMissingScene() {
        AiModelCatalog catalog = new AiModelCatalog(properties());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> catalog.requireScene("missing.scene"));
        assertTrue(ex.getMessage().contains("missing.scene"));
    }

    @Test
    void validate_rejectsEnabledOpenAiCompatibleModelWithoutApiKeyEnv() {
        AiRuntimeProperties properties = properties();
        AiRuntimeProperties.ModelProperties model = new AiRuntimeProperties.ModelProperties();
        model.setProvider("openai");
        model.setModelName("gpt-4o");
        model.setBaseUrl("https://api.openai.com");
        model.setEnabled(true);
        properties.getModels().put("openai-no-key-env", model);
        AiModelCatalog catalog = new AiModelCatalog(properties);

        BusinessException ex = assertThrows(BusinessException.class, catalog::validate);
        assertTrue(ex.getMessage().contains("API Key 来源"));
    }

    @Test
    void hybridCatalog_returnsYamlSourceWhenOnlyYamlModelExists() {
        AiModelConfigRepository repository = mock(AiModelConfigRepository.class);
        when(repository.findAllByOrderBySortOrderAsc()).thenReturn(List.of());
        AiModelCatalog catalog = new AiModelCatalog(properties(), repository);

        AiModelCatalog.ModelView view = catalog.findModelView("qwen3-max").orElseThrow();
        AiModelDefinition definition = catalog.requireEnabledModel("qwen3-max");

        assertEquals(AiModelDefinition.SOURCE_YAML, view.source());
        assertEquals(AiModelDefinition.SOURCE_YAML, definition.source());
        assertEquals("qwen3-max-2026-01-23", definition.modelName());
    }

    @Test
    void hybridCatalog_dbModelWithSameModelIdOverridesYamlModel() {
        AiModelConfigRepository repository = mock(AiModelConfigRepository.class);
        when(repository.findAllByOrderBySortOrderAsc()).thenReturn(List.of(dbModel(
                10L,
                "qwen3-max",
                "dashscope",
                "qwen3-max-db",
                "DB 通义千问3 Max",
                true,
                20
        )));
        AiModelCatalog catalog = new AiModelCatalog(properties(), repository);

        AiModelCatalog.ModelView view = catalog.findModelView("qwen3-max").orElseThrow();
        AiModelDefinition definition = catalog.requireEnabledModel("qwen3-max");

        assertEquals(AiModelDefinition.SOURCE_DB, view.source());
        assertEquals(AiModelDefinition.SOURCE_DB, definition.source());
        assertEquals(10L, definition.id());
        assertEquals("qwen3-max-db", definition.modelName());
        assertEquals("DB 通义千问3 Max", view.displayName());
    }

    @Test
    void hybridCatalog_disabledDbModelOverridesEnabledYamlModel() {
        AiModelConfigRepository repository = mock(AiModelConfigRepository.class);
        when(repository.findAllByOrderBySortOrderAsc()).thenReturn(List.of(dbModel(
                11L,
                "qwen3-max",
                "dashscope",
                "qwen3-max-disabled-db",
                "DB disabled",
                false,
                20
        )));
        AiModelCatalog catalog = new AiModelCatalog(properties(), repository);

        BusinessException ex = assertThrows(BusinessException.class,
                () -> catalog.requireEnabledModel("qwen3-max"));
        AiModelCatalog.ModelView adminView = catalog.findModelView("qwen3-max").orElseThrow();

        assertTrue(ex.getMessage().contains("qwen3-max"));
        assertTrue(catalog.listModels(false).isEmpty());
        assertEquals(AiModelDefinition.SOURCE_DB, adminView.source());
        assertFalse(adminView.enabled());
    }

    @Test
    void refresh_fallsBackToYamlAfterDbModelIsDeleted() {
        AiModelConfigRepository repository = mock(AiModelConfigRepository.class);
        when(repository.findAllByOrderBySortOrderAsc())
                .thenReturn(List.of(dbModel(
                        12L,
                        "qwen3-max",
                        "dashscope",
                        "qwen3-max-db",
                        "DB 通义千问3 Max",
                        true,
                        20
                )))
                .thenReturn(List.of());
        AiModelCatalog catalog = new AiModelCatalog(properties(), repository);
        assertEquals(AiModelDefinition.SOURCE_DB, catalog.requireEnabledModel("qwen3-max").source());

        catalog.refresh("db model deleted");

        AiModelDefinition fallback = catalog.requireEnabledModel("qwen3-max");
        assertEquals(AiModelDefinition.SOURCE_YAML, fallback.source());
        assertNull(fallback.id());
        assertEquals("qwen3-max-2026-01-23", fallback.modelName());
        verify(repository, times(2)).findAllByOrderBySortOrderAsc();
    }

    static AiRuntimeProperties properties() {
        AiRuntimeProperties properties = new AiRuntimeProperties();
        properties.setDefaultModelId("qwen3-max");

        AiRuntimeProperties.ModelProperties qwen = new AiRuntimeProperties.ModelProperties();
        qwen.setProvider("dashscope");
        qwen.setModelName("qwen3-max-2026-01-23");
        qwen.setDisplayName("通义千问3 Max");
        qwen.setEnabled(true);
        qwen.setTemperature(0.7);
        properties.getModels().put("qwen3-max", qwen);

        AiRuntimeProperties.ModelProperties disabled = new AiRuntimeProperties.ModelProperties();
        disabled.setProvider("openai");
        disabled.setModelName("gpt-4o");
        disabled.setBaseUrl("https://api.openai.com");
        disabled.setEnabled(false);
        properties.getModels().put("disabled-model", disabled);

        AiRuntimeProperties.SceneProperties chat = new AiRuntimeProperties.SceneProperties();
        chat.setModelId("qwen3-max");
        chat.setSystemPrompt("classpath:prompts/study-friend/system.st");
        chat.setTemperature(0.2);
        properties.getScenes().put(AiScenes.STUDY_FRIEND_CHAT, chat);

        return properties;
    }

    private static AiModelConfig dbModel(Long id,
                                         String modelId,
                                         String provider,
                                         String modelName,
                                         String displayName,
                                         boolean enabled,
                                         int sortOrder) {
        AiModelConfig model = new AiModelConfig();
        model.setId(id);
        model.setModelId(modelId);
        model.setProvider(provider);
        model.setModelName(modelName);
        model.setDisplayName(displayName);
        model.setEnabled(enabled);
        model.setSortOrder(sortOrder);
        model.setTemperature(BigDecimal.valueOf(0.3));
        return model;
    }
}

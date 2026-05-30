package fun.javierchen.jcaiagentbackend.app;

import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AiClientFactoryTest {

    @Test
    void builder_usesSceneModelAndRendersSystemPrompt() {
        AiModelCatalog catalog = new AiModelCatalog(AiModelCatalogTest.properties());
        ChatModelRegistry registry = mock(ChatModelRegistry.class);
        PromptTemplateService promptTemplateService = mock(PromptTemplateService.class);
        ChatModel chatModel = mock(ChatModel.class);
        when(registry.resolve("qwen3-max")).thenReturn(chatModel);
        when(promptTemplateService.render(eq("classpath:prompts/study-friend/system.st"), anyMap()))
                .thenReturn("system prompt");

        AiClientFactory factory = new AiClientFactory(registry, catalog, promptTemplateService);

        ChatClient.Builder builder = factory.builder(AiScenes.STUDY_FRIEND_CHAT, null,
                Map.of("web_search_instruction", ""));

        assertNotNull(builder.build());
        verify(registry).resolve("qwen3-max");
        verify(promptTemplateService).render(eq("classpath:prompts/study-friend/system.st"), anyMap());
    }

    @Test
    void builder_usesExplicitModelOverrideWhenProvided() {
        AiRuntimeProperties properties = AiModelCatalogTest.properties();
        AiRuntimeProperties.ModelProperties override = new AiRuntimeProperties.ModelProperties();
        override.setProvider("dashscope");
        override.setModelName("qwen-turbo");
        override.setEnabled(true);
        properties.getModels().put("qwen-turbo", override);
        AiModelCatalog catalog = new AiModelCatalog(properties);
        ChatModelRegistry registry = mock(ChatModelRegistry.class);
        PromptTemplateService promptTemplateService = mock(PromptTemplateService.class);
        when(registry.resolve("qwen-turbo")).thenReturn(mock(ChatModel.class));
        when(promptTemplateService.render(anyString(), anyMap())).thenReturn("system prompt");

        AiClientFactory factory = new AiClientFactory(registry, catalog, promptTemplateService);
        factory.builder(AiScenes.STUDY_FRIEND_CHAT, "qwen-turbo", Map.of()).build();

        verify(registry).resolve("qwen-turbo");
    }

    @Test
    void chatModel_appliesSceneOptionsToDirectModelUse() {
        AiModelCatalog catalog = new AiModelCatalog(AiModelCatalogTest.properties());
        ChatModelRegistry registry = mock(ChatModelRegistry.class);
        when(registry.resolve("qwen3-max")).thenReturn(mock(ChatModel.class));

        AiClientFactory factory = new AiClientFactory(registry, catalog, mock(PromptTemplateService.class));
        ChatModel chatModel = factory.chatModel(AiScenes.STUDY_FRIEND_CHAT);

        assertEquals("qwen3-max-2026-01-23", chatModel.getDefaultOptions().getModel());
        assertEquals(0.2, chatModel.getDefaultOptions().getTemperature());
        verify(registry).resolve("qwen3-max");
    }

    @Test
    void builder_rejectsMissingScene() {
        AiClientFactory factory = new AiClientFactory(
                mock(ChatModelRegistry.class),
                new AiModelCatalog(AiModelCatalogTest.properties()),
                mock(PromptTemplateService.class));

        assertThrows(BusinessException.class, () -> factory.builder("missing.scene", null, Map.of()));
    }
}

package fun.javierchen.jcaiagentbackend.app;

import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 多模型集成测试
 * <p>
 * 从 YAML catalog 读取已启用的模型，通过 ChatModelRegistry 解析后发送一条简单消息，
 * 验证端到端流程可用。
 * <p>
 * 前置条件：
 * <ol>
 *   <li>至少有一条 jc-ai-agent.ai.models.enabled=true 的记录</li>
 *   <li>对应 provider 的 API Key 已通过环境变量配置</li>
 * </ol>
 * <p>
 * 运行方式（Maven）：
 * <pre>mvn test -Dtest=MultiModelIntegrationTest -pl .</pre>
 * <p>
 * 运行方式（IntelliJ）：右键此类或单个方法 → Run
 */
@Slf4j
@SpringBootTest
@ActiveProfiles("local")
class MultiModelIntegrationTest {

    @Autowired
    private ChatModelRegistry chatModelRegistry;

    @Autowired
    private AiModelCatalog aiModelCatalog;

    /**
     * 遍历数据库中所有 enabled 的模型，逐一发送 "你好" 并验证能收到非空回复
     */
    @Test
    void testAllEnabledModels() {
        List<AiModelCatalog.ModelView> enabledModels = aiModelCatalog.listModels(false);
        assertFalse(enabledModels.isEmpty(), "YAML 中没有已启用的模型，请配置 jc-ai-agent.ai.models");

        for (AiModelCatalog.ModelView config : enabledModels) {
            Assumptions.assumeTrue(liveAiTestsEnabled() && hasApiKeyConfigured(config.provider()),
                    "No API key configured for live model smoke test: " + config.provider());
            String modelId = config.modelId();
            log.info("========== 测试模型: {} ({}) ==========", config.displayName(), modelId);

            ChatModel chatModel = chatModelRegistry.resolve(modelId);
            assertNotNull(chatModel, "ChatModelRegistry 返回 null: " + modelId);

            String response = ChatClient.builder(chatModel)
                    .build()
                    .prompt("你好，请用一句话介绍你自己。")
                    .call()
                    .content();

            log.info("模型 {} 回复: {}", modelId, response);
            assertNotNull(response, "模型 " + modelId + " 返回了 null");
            assertFalse(response.isBlank(), "模型 " + modelId + " 返回了空字符串");
        }
    }

    /**
     * 测试默认模型（qwen3-max）能正常解析和调用
     */
    @Test
    void testDefaultModel() {
        AiModelCatalog.ModelView defaultModel = aiModelCatalog.findModelView(aiModelCatalog.defaultModelId())
                .orElseThrow();
        Assumptions.assumeTrue(liveAiTestsEnabled() && hasApiKeyConfigured(defaultModel.provider()),
                "No API key configured for live default model smoke test");
        ChatModel chatModel = chatModelRegistry.resolve(null);
        assertNotNull(chatModel, "默认模型解析失败");

        String response = ChatClient.builder(chatModel)
                .build()
                .prompt("1+1=?")
                .call()
                .content();

        log.info("默认模型回复: {}", response);
        assertNotNull(response);
        assertFalse(response.isBlank());
    }

    private boolean hasApiKeyConfigured(String provider) {
        if ("dashscope".equalsIgnoreCase(provider)) {
            return hasTextEnv("JC_AI_AGENT_API_KEY");
        }
        if ("deepseek".equalsIgnoreCase(provider)) {
            return hasTextEnv("DEEPSEEK_API_KEY");
        }
        if ("openai".equalsIgnoreCase(provider)) {
            return hasTextEnv("OPENAI_API_KEY");
        }
        if ("kimi".equalsIgnoreCase(provider)) {
            return hasTextEnv("MOONSHOT_API_KEY");
        }
        return false;
    }

    private boolean hasTextEnv(String name) {
        String value = System.getenv(name);
        return value != null && !value.isBlank();
    }

    private boolean liveAiTestsEnabled() {
        return "true".equalsIgnoreCase(System.getenv("JC_LIVE_AI_TESTS"))
                || Boolean.getBoolean("JC_LIVE_AI_TESTS");
    }
}

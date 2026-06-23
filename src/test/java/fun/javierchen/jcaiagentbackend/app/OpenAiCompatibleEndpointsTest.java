package fun.javierchen.jcaiagentbackend.app;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OpenAiCompatibleEndpointsTest {

    @Test
    void appendsDefaultV1WhenMissing() {
        assertEquals(
                "https://api.deepseek.com/v1",
                OpenAiCompatibleEndpoints.resolveBaseUrl("https://api.deepseek.com", null));
        assertEquals(
                "https://dashscope.aliyuncs.com/compatible-mode/v1",
                OpenAiCompatibleEndpoints.resolveBaseUrl("https://dashscope.aliyuncs.com/compatible-mode/", null));
    }

    @Test
    void keepsExistingVersionPrefix() {
        assertEquals(
                "https://api.groq.com/openai/v1",
                OpenAiCompatibleEndpoints.resolveBaseUrl("https://api.groq.com/openai/v1", null));
    }

    @Test
    void derivesVersionPrefixFromCompletionsPath() {
        assertEquals(
                "https://open.bigmodel.cn/api/paas/v4",
                OpenAiCompatibleEndpoints.resolveBaseUrl(
                        "https://open.bigmodel.cn/api/paas",
                        "/v4/chat/completions"));
    }
}

package fun.javierchen.jcaiagentbackend.app;

import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.DefaultResourceLoader;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class PromptTemplateServiceTest {

    private final PromptTemplateService promptTemplateService =
            new PromptTemplateService(new DefaultResourceLoader());

    @Test
    void render_loadsClasspathTemplateAndSubstitutesParams() {
        String rendered = promptTemplateService.render("classpath:prompts/study-friend/system.st",
                Map.of("web_search_instruction", "请结合网页资料。"));

        assertTrue(rendered.contains("帮助用户解决学习上的各种问题"));
        assertTrue(rendered.contains("请结合网页资料。"));
    }

    @Test
    void render_rejectsMissingTemplate() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> promptTemplateService.render("classpath:prompts/missing.st", Map.of()));
        assertTrue(ex.getMessage().contains("prompt 模板不存在"));
    }
}

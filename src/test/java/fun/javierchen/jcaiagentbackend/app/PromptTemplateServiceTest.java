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
                Map.of(
                        "document_context_instruction", "请根据当前文档状态处理问题。",
                        "web_search_instruction", "请结合网页资料。"
                ));

        assertTrue(rendered.contains("帮助用户解决学习上的各种问题"));
        assertTrue(rendered.contains("循循善诱的教学方式"));
        assertTrue(rendered.contains("友好且诚实"));
        assertTrue(rendered.contains("请根据当前文档状态处理问题。"));
        assertTrue(rendered.contains("请结合网页资料。"));
    }

    @Test
    void render_loadsStudyFriendWebSearchTemplates() {
        String withSources = promptTemplateService.render(
                "classpath:prompts/study-friend/web-search-with-sources.st", Map.of());
        String withoutSources = promptTemplateService.render(
                "classpath:prompts/study-friend/web-search-without-sources.st", Map.of());

        assertTrue(withSources.contains("联网搜索结果"));
        assertTrue(withoutSources.contains("没有联网搜索资料"));
    }

    @Test
    void render_loadsStudyFriendDocumentContextTemplates() {
        Map<String, Object> params = Map.of(
                "total_document_count", 2,
                "indexed_document_count", 1
        );

        String noTenant = promptTemplateService.render(
                "classpath:prompts/study-friend/document-context-no-tenant.st", params);
        String empty = promptTemplateService.render(
                "classpath:prompts/study-friend/document-context-empty.st", params);
        String pending = promptTemplateService.render(
                "classpath:prompts/study-friend/document-context-pending.st", params);
        String ready = promptTemplateService.render(
                "classpath:prompts/study-friend/document-context-ready.st", params);

        assertTrue(noTenant.contains("没有可用的租户上下文"));
        assertTrue(empty.contains("还没有上传文档"));
        assertTrue(pending.contains("已有 2 个文档记录"));
        assertTrue(ready.contains("已有 1 个已索引文档"));
    }

    @Test
    void render_rejectsMissingTemplate() {
        BusinessException ex = assertThrows(BusinessException.class,
                () -> promptTemplateService.render("classpath:prompts/missing.st", Map.of()));
        assertTrue(ex.getMessage().contains("prompt 模板不存在"));
    }
}

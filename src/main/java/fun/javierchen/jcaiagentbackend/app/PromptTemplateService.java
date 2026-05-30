package fun.javierchen.jcaiagentbackend.app;

import fun.javierchen.jcaiagentbackend.common.ErrorCode;
import fun.javierchen.jcaiagentbackend.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import org.springframework.util.FileCopyUtils;
import org.springframework.util.StringUtils;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
@RequiredArgsConstructor
public class PromptTemplateService {

    private final ResourceLoader resourceLoader;

    private final ConcurrentHashMap<String, String> templateCache = new ConcurrentHashMap<>();

    public String render(String location, Map<String, Object> params) {
        if (!StringUtils.hasText(location)) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "prompt 模板路径不能为空");
        }
        String template = templateCache.computeIfAbsent(location, this::loadTemplate);
        return new PromptTemplate(template).render(params == null ? Map.of() : params);
    }

    private String loadTemplate(String location) {
        try {
            Resource resource = resourceLoader.getResource(location);
            if (!resource.exists()) {
                throw new BusinessException(ErrorCode.NOT_FOUND_ERROR, "prompt 模板不存在: " + location);
            }
            try (InputStreamReader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
                return FileCopyUtils.copyToString(reader);
            }
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(ErrorCode.OPERATION_ERROR, "prompt 模板加载失败: " + location);
        }
    }
}

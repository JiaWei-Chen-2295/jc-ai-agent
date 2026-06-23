package fun.javierchen.jcaiagentbackend.app;

import org.springframework.util.StringUtils;

/**
 * 将模型目录中的 baseUrl / completionsPath 转为 OpenAI Java SDK 4.x 所需的 baseUrl。
 *
 * <p>SDK 会在 baseUrl 后追加 {@code /chat/completions}，因此 baseUrl 必须以版本前缀结尾
 *（如 {@code /v1}），而不能只配置到域名根路径。</p>
 */
public final class OpenAiCompatibleEndpoints {

    private static final String CHAT_COMPLETIONS_SUFFIX = "/chat/completions";
    private static final String DEFAULT_VERSION_PREFIX = "/v1";

    private OpenAiCompatibleEndpoints() {
    }

    public static String resolveBaseUrl(String baseUrl, String completionsPath) {
        if (!StringUtils.hasText(baseUrl)) {
            return baseUrl;
        }
        String normalizedBase = baseUrl.strip().replaceAll("/+$", "");
        if (endsWithVersionPrefix(normalizedBase)) {
            return normalizedBase;
        }
        return normalizedBase + resolveVersionPrefix(completionsPath);
    }

    private static String resolveVersionPrefix(String completionsPath) {
        if (!StringUtils.hasText(completionsPath)) {
            return DEFAULT_VERSION_PREFIX;
        }
        String path = completionsPath.strip();
        if (!path.startsWith("/")) {
            path = "/" + path;
        }
        if (path.endsWith(CHAT_COMPLETIONS_SUFFIX)) {
            return path.substring(0, path.length() - CHAT_COMPLETIONS_SUFFIX.length());
        }
        return path;
    }

    private static boolean endsWithVersionPrefix(String baseUrl) {
        return baseUrl.matches("(?i).*/v\\d+$");
    }
}

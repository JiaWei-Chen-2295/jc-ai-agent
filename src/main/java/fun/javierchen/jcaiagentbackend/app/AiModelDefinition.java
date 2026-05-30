package fun.javierchen.jcaiagentbackend.app;

public record AiModelDefinition(
        Long id,
        String source,
        String modelId,
        String provider,
        String modelName,
        String displayName,
        String baseUrl,
        String completionsPath,
        String apiKeyEnv,
        String apiKeyEnc,
        Double temperature,
        Integer maxTokens,
        String description,
        String iconUrl,
        boolean enabled,
        int sortOrder
) {

    public static final String SOURCE_DB = "DB";
    public static final String SOURCE_YAML = "YAML";
}

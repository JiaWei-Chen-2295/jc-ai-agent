package fun.javierchen.jcaiagentbackend.app;

public record AiModelCatalogChangedEvent(
        String modelId,
        boolean evictAll,
        String action
) {
}

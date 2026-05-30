package fun.javierchen.jcaiagentbackend.app;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public record ModelCatalogSnapshot(
        Map<String, AiModelDefinition> modelsById,
        List<AiModelDefinition> publicModels,
        List<AiModelDefinition> adminModels,
        Instant refreshedAt
) {
}

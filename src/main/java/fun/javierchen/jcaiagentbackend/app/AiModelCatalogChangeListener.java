package fun.javierchen.jcaiagentbackend.app;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class AiModelCatalogChangeListener {

    private final AiModelCatalog aiModelCatalog;
    private final ChatModelRegistry chatModelRegistry;

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(AiModelCatalogChangedEvent event) {
        aiModelCatalog.refresh(event.action());
        if (event.evictAll()) {
            chatModelRegistry.evictAll();
        } else {
            chatModelRegistry.evict(event.modelId());
        }
        log.info("AI model catalog refreshed after {} for modelId='{}'", event.action(), event.modelId());
    }
}

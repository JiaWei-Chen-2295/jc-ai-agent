package fun.javierchen.jcaiagentbackend.rag.application.ingestion.enrichment;

import fun.javierchen.jcaiagentbackend.app.AiClientFactory;
import fun.javierchen.jcaiagentbackend.app.AiScenes;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.document.Document;
import org.springframework.ai.model.transformer.KeywordMetadataEnricher;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 用于封装增强文档的元数据
 */
@Component
@RequiredArgsConstructor
public class KeywordEnricher {

    private final AiClientFactory aiClientFactory;

    public List<Document> enrich(List<Document> documentList) {
        ChatModel chatModel = aiClientFactory.chatModel(AiScenes.RAG_KEYWORD_ENRICH);
        KeywordMetadataEnricher keywordMetadataEnricher = new KeywordMetadataEnricher(chatModel, 5);
        return keywordMetadataEnricher.apply(documentList);
    }
}

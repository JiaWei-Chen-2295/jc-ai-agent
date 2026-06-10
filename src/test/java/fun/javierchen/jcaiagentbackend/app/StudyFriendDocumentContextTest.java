package fun.javierchen.jcaiagentbackend.app;

import fun.javierchen.jcaiagentbackend.rag.model.enums.DocumentStatus;
import fun.javierchen.jcaiagentbackend.repository.StudyFriendDocumentRepository;
import fun.javierchen.jcaiagentbackend.websearch.FirecrawlMcpSearchService;
import fun.javierchen.jcaiagentbackend.websearch.WebSearchProperties;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class StudyFriendDocumentContextTest {

    @Test
    void resolveDocumentKnowledgeContext_usesEmptyPromptWhenTenantHasNoDocuments() throws Exception {
        AiClientFactory aiClientFactory = templateEchoingFactory();
        StudyFriendDocumentRepository documentRepository = mock(StudyFriendDocumentRepository.class);
        when(documentRepository.countByTenantId(1L)).thenReturn(0L);
        when(documentRepository.countByTenantIdAndStatus(1L, DocumentStatus.INDEXED)).thenReturn(0L);

        Object context = invokeResolveDocumentKnowledgeContext(newStudyFriend(aiClientFactory, documentRepository), 1L);

        assertFalse(hasIndexedDocuments(context));
        assertTrue(instruction(context).contains("document-context-empty.st"));
    }

    @Test
    void resolveDocumentKnowledgeContext_enablesRagOnlyWhenIndexedDocumentsExist() throws Exception {
        AiClientFactory aiClientFactory = templateEchoingFactory();
        StudyFriendDocumentRepository documentRepository = mock(StudyFriendDocumentRepository.class);
        when(documentRepository.countByTenantId(1L)).thenReturn(3L);
        when(documentRepository.countByTenantIdAndStatus(1L, DocumentStatus.INDEXED)).thenReturn(2L);

        Object context = invokeResolveDocumentKnowledgeContext(newStudyFriend(aiClientFactory, documentRepository), 1L);

        assertTrue(hasIndexedDocuments(context));
        assertTrue(instruction(context).contains("document-context-ready.st"));
    }

    private static AiClientFactory templateEchoingFactory() {
        AiClientFactory aiClientFactory = mock(AiClientFactory.class);
        when(aiClientFactory.renderPromptTemplate(anyString(), anyMap()))
                .thenAnswer(invocation -> invocation.getArgument(0, String.class));
        return aiClientFactory;
    }

    private static StudyFriend newStudyFriend(AiClientFactory aiClientFactory,
                                              StudyFriendDocumentRepository documentRepository) {
        return new StudyFriend(
                aiClientFactory,
                mock(FirecrawlMcpSearchService.class),
                new WebSearchProperties(),
                documentRepository
        );
    }

    private static Object invokeResolveDocumentKnowledgeContext(StudyFriend studyFriend, Long tenantId) throws Exception {
        Method method = StudyFriend.class.getDeclaredMethod("resolveDocumentKnowledgeContext", Long.class);
        method.setAccessible(true);
        return method.invoke(studyFriend, tenantId);
    }

    private static boolean hasIndexedDocuments(Object context) throws Exception {
        Method method = context.getClass().getDeclaredMethod("hasIndexedDocuments");
        method.setAccessible(true);
        return (boolean) method.invoke(context);
    }

    private static String instruction(Object context) throws Exception {
        Method method = context.getClass().getDeclaredMethod("instruction");
        method.setAccessible(true);
        return (String) method.invoke(context);
    }
}

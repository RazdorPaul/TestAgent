package my.project.agent;

import my.project.config.AppConfig;
import my.project.memory.ChatSession;
import my.project.model.GenerationParams;
import my.project.model.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SimpleAgentTest {

    @Mock
    private LlmClient mockLlmClient;

    private ChatSession session;
    private SimpleAgent agent;
    private AppConfig config;

    @BeforeEach
    void setUp() {
        session = new ChatSession(mockLlmClient);
        config = AppConfig.defaults();
        agent = new SimpleAgent(mockLlmClient, session, config);
    }

    @Test
    void processInput_shouldAddUserMessageToHistory() {
        doNothing().when(mockLlmClient).generateStream(anyString(), any(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Привет", callback);

        assertEquals(1, session.getHistory().size());
        assertEquals("Привет", session.getHistory().get(0).content());
        assertTrue(session.getHistory().get(0).isUser());
    }

    @Test
    void processInput_shouldCallGenerateStreamWithPrompt() {
        doNothing().when(mockLlmClient).generateStream(anyString(), any(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Привет", callback);

        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<GenerationParams> paramsCaptor = ArgumentCaptor.forClass(GenerationParams.class);

        verify(mockLlmClient).generateStream(
                promptCaptor.capture(),
                paramsCaptor.capture(),
                any(),
                any(),
                any()
        );

        String prompt = promptCaptor.getValue();
        assertTrue(prompt.contains("<|im_start|>system"));
        assertTrue(prompt.contains("Привет"));
        assertEquals(config.generationParams(), paramsCaptor.getValue());
    }

    @Test
    void processInput_shouldResetCancelFlag() {
        doNothing().when(mockLlmClient).generateStream(anyString(), any(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Тест", callback);

        verify(mockLlmClient).resetCancel();
    }

    @Test
    void processInput_shouldForwardTokensToCallback() {
        doAnswer(invocation -> {
            Consumer<String> onToken = invocation.getArgument(2);
            onToken.accept("При");
            onToken.accept("При вет");
            onToken.accept("Привет!");
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Скажи привет", callback);

        verify(callback, times(3)).onToken(anyString());
        verify(callback).onToken("При");
        verify(callback).onToken("При вет");
        verify(callback).onToken("Привет!");
    }

    @Test
    void processInput_shouldCallOnCompleteWithFinalResponse() {
        doAnswer(invocation -> {
            Consumer<String> onToken = invocation.getArgument(2);
            Runnable onComplete = invocation.getArgument(3);
            onToken.accept("Ответ");
            onToken.accept("Ответ модели");
            onComplete.run();
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Вопрос", callback);

        verify(callback).onComplete("Ответ модели");
    }

    @Test
    void processInput_shouldSaveAssistantResponseToHistory() {
        doAnswer(invocation -> {
            Consumer<String> onToken = invocation.getArgument(2);
            Runnable onComplete = invocation.getArgument(3);
            onToken.accept("Здравствуйте");
            onComplete.run();
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Привет", callback);

        assertEquals(2, session.getHistory().size());
        assertEquals("Здравствуйте", session.getHistory().get(1).content());
        assertFalse(session.getHistory().get(1).isUser());
    }

    @Test
    void processInput_shouldNotSaveEmptyResponseToHistory() {
        doAnswer(invocation -> {
            Runnable onComplete = invocation.getArgument(3);
            onComplete.run();
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Вопрос", callback);

        assertEquals(1, session.getHistory().size());
    }

    @Test
    void processInput_shouldCallOnError_whenGenerationFails() {
        // Имитируем ошибку генерации
        doAnswer(invocation -> {
            Consumer<String> onError = invocation.getArgument(4);
            onError.accept("Ошибка генерации: timeout");
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Вопрос", callback);

        // Проверяем, что onError был вызван
        verify(callback).onError("Ошибка генерации: timeout");

        // В истории должно быть только 1 сообщение (пользователь) — ошибка НЕ сохраняется в историю!
        assertEquals(1, session.getHistory().size());
    }

    @Test
    void cancel_shouldCallLlmClientCancel() {
        agent.cancel();
        verify(mockLlmClient).cancel();
    }

    @Test
    void processInput_shouldCheckSummarizationAfterResponse() {
        for (int i = 0; i < 19; i++) {
            session.addUserMessage("Сообщение " + i);
            session.addAssistantMessage("Ответ " + i);
        }

        when(mockLlmClient.generate(anyString(), eq(GenerationParams.forSummarization())))
                .thenReturn("Резюме диалога");

        doAnswer(invocation -> {
            Consumer<String> onToken = invocation.getArgument(2);
            Runnable onComplete = invocation.getArgument(3);
            onToken.accept("Ответ");
            onComplete.run();
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Финальное сообщение", callback);

        verify(mockLlmClient, timeout(1000).atLeastOnce())
                .generate(anyString(), eq(GenerationParams.forSummarization()));
    }
}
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
        // Заглушка для generateStream — ничего не делаем
        doNothing().when(mockLlmClient).generateStream(anyString(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Привет", callback);

        assertEquals(1, session.getHistory().size());
        assertEquals("Привет", session.getHistory().get(0).content());
        assertTrue(session.getHistory().get(0).isUser());
    }

    @Test
    void processInput_shouldCallGenerateStreamWithPrompt() {
        doNothing().when(mockLlmClient).generateStream(anyString(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Привет", callback);

        // Проверяем, что generateStream был вызван с правильными параметрами
        ArgumentCaptor<String> promptCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<GenerationParams> paramsCaptor = ArgumentCaptor.forClass(GenerationParams.class);

        verify(mockLlmClient).generateStream(
                promptCaptor.capture(),
                paramsCaptor.capture(),
                any(),
                any()
        );

        // Промпт должен содержать системную инструкцию и сообщение пользователя
        String prompt = promptCaptor.getValue();
        assertTrue(prompt.contains("<|im_start|>system"));
        assertTrue(prompt.contains("Привет"));

        // Параметры должны быть из конфига
        assertEquals(config.generationParams(), paramsCaptor.getValue());
    }

    @Test
    void processInput_shouldResetCancelFlag() {
        doNothing().when(mockLlmClient).generateStream(anyString(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Тест", callback);

        verify(mockLlmClient).resetCancel();
    }

    @Test
    void processInput_shouldForwardTokensToCallback() {
        // Настраиваем мок: при вызове generateStream сразу вызываем onToken несколько раз
        doAnswer(invocation -> {
            Consumer<String> onToken = invocation.getArgument(2);
            onToken.accept("При");
            onToken.accept("При вет");
            onToken.accept("Привет!");
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Скажи привет", callback);

        // Проверяем, что onToken был вызван 3 раза с накапливающимся текстом
        verify(callback, times(3)).onToken(anyString());
        verify(callback).onToken("При");
        verify(callback).onToken("При вет");
        verify(callback).onToken("Привет!");
    }

    @Test
    void processInput_shouldCallOnCompleteWithFinalResponse() {
        // Настраиваем мок: при вызове generateStream сразу вызываем onComplete
        doAnswer(invocation -> {
            Consumer<String> onToken = invocation.getArgument(2);
            Runnable onComplete = invocation.getArgument(3);
            onToken.accept("Ответ");
            onToken.accept("Ответ модели");
            onComplete.run();
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Вопрос", callback);

        // Проверяем, что onComplete был вызван с финальным ответом
        verify(callback).onComplete("Ответ модели");
    }

    @Test
    void processInput_shouldSaveAssistantResponseToHistory() {
        // Настраиваем мок: генерация возвращает ответ
        doAnswer(invocation -> {
            Consumer<String> onToken = invocation.getArgument(2);
            Runnable onComplete = invocation.getArgument(3);
            onToken.accept("Здравствуйте");
            onComplete.run();
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Привет", callback);

        // В истории должно быть 2 сообщения: пользователь + ассистент
        assertEquals(2, session.getHistory().size());
        assertEquals("Здравствуйте", session.getHistory().get(1).content());
        assertFalse(session.getHistory().get(1).isUser());
    }

    @Test
    void processInput_shouldNotSaveEmptyResponseToHistory() {
        // Настраиваем мок: генерация возвращает пустой ответ
        doAnswer(invocation -> {
            Runnable onComplete = invocation.getArgument(3);
            onComplete.run();
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Вопрос", callback);

        // В истории должно быть только 1 сообщение (пользователь)
        // addAssistantMessage("") не добавляет в историю
        assertEquals(1, session.getHistory().size());
    }

    @Test
    void cancel_shouldCallLlmClientCancel() {
        agent.cancel();
        verify(mockLlmClient).cancel();
    }

    @Test
    void processInput_shouldCheckSummarizationAfterResponse() {
        // Добавляем 19 сообщений, чтобы на 20-м сработала суммаризация
        for (int i = 0; i < 19; i++) {
            session.addUserMessage("Сообщение " + i);
            session.addAssistantMessage("Ответ " + i);
        }

        // Настраиваем generate для суммаризации
        when(mockLlmClient.generate(anyString(), eq(GenerationParams.forSummarization())))
                .thenReturn("Резюме диалога");

        // Настраиваем generateStream для основного ответа
        doAnswer(invocation -> {
            Consumer<String> onToken = invocation.getArgument(2);
            Runnable onComplete = invocation.getArgument(3);
            onToken.accept("Ответ");
            onComplete.run();
            return null;
        }).when(mockLlmClient).generateStream(anyString(), any(), any(), any());

        AgentCallback callback = mock(AgentCallback.class);
        agent.processInput("Финальное сообщение", callback);

        // Даём время на фоновый поток суммаризации
        try {
            Thread.sleep(200);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }

        // Проверяем, что generate был вызван для суммаризации
        verify(mockLlmClient, timeout(1000).atLeastOnce())
                .generate(anyString(), eq(GenerationParams.forSummarization()));
    }
}
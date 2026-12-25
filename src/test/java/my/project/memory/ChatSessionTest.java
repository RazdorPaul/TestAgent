package my.project.memory;

import my.project.model.GenerationParams;
import my.project.model.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatSessionTest {

    @Mock
    private LlmClient mockLlmClient;

    private ChatSession session;

    @BeforeEach
    void setUp() {
        // lenient() — Mockito не будет ругаться, если stubbing не используется в конкретном тесте
        lenient().doAnswer(invocation -> {
            Runnable task = invocation.getArgument(0);
            task.run();
            return null;
        }).when(mockLlmClient).submitInferenceTask(any(Runnable.class));

        session = new ChatSession(mockLlmClient);
    }

    @Test
    void addUserMessage_shouldAddToHistory() {
        session.addUserMessage("Привет");
        assertEquals(1, session.getHistory().size());
        assertEquals("Привет", session.getHistory().get(0).content());
        assertTrue(session.getHistory().get(0).isUser());
    }

    @Test
    void addAssistantMessage_shouldAddNormalResponse() {
        session.addAssistantMessage("Здравствуйте");
        assertEquals(1, session.getHistory().size());
        assertFalse(session.getHistory().get(0).isUser());
    }

    @Test
    void addAssistantMessage_shouldSkipEmpty() {
        session.addAssistantMessage("");
        assertTrue(session.getHistory().isEmpty());
    }

    @Test
    void addAssistantMessage_shouldSkipNull() {
        session.addAssistantMessage(null);
        assertTrue(session.getHistory().isEmpty());
    }

    @Test
    void buildPrompt_shouldContainSystemInstruction() {
        String prompt = session.buildPrompt();
        assertTrue(prompt.contains("<|im_start|>system"));
        assertTrue(prompt.contains("Ты полезный ИИ-ассистент"));
    }

    @Test
    void buildPrompt_shouldContainMessages() {
        session.addUserMessage("Привет");
        session.addAssistantMessage("Здравствуйте");
        String prompt = session.buildPrompt();
        assertTrue(prompt.contains("Привет"));
        assertTrue(prompt.contains("Здравствуйте"));
    }

    @Test
    void buildPrompt_shouldLimitToRecentWindow() {
        for (int i = 0; i < 25; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        String prompt = session.buildPrompt();
        assertFalse(prompt.contains("Сообщение 0"));
        assertTrue(prompt.contains("Сообщение 24"));
    }

    @Test
    void buildPrompt_shouldIncludeSummaryWhenPresent() throws Exception {
        var field = ChatSession.class.getDeclaredField("conversationSummary");
        field.setAccessible(true);
        field.set(session, "Пользователь Павел, Java-разработчик.");

        String prompt = session.buildPrompt();
        assertTrue(prompt.contains("КОНТЕКСТ ПРЕДЫДУЩЕГО ДИАЛОГА"));
        assertTrue(prompt.contains("Пользователь Павел"));
    }

    @Test
    void getHistory_shouldReturnUnmodifiableList() {
        session.addUserMessage("Привет");
        assertThrows(UnsupportedOperationException.class, () -> {
            session.getHistory().add(new ChatSession.Message("hack", true));
        });
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldNotTriggerBelowThreshold() throws InterruptedException {
        for (int i = 0; i < 19; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        session.checkAndSummarizeIfNeeded();

        verify(mockLlmClient, never()).submitInferenceTask(any(Runnable.class));
        assertEquals("", session.getConversationSummary());
        assertFalse(session.isSummarizing());
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldTriggerAtThreshold() {
        when(mockLlmClient.generate(anyString(), eq(GenerationParams.forSummarization())))
                .thenReturn("Краткое резюме диалога");

        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        session.checkAndSummarizeIfNeeded();

        verify(mockLlmClient).submitInferenceTask(any(Runnable.class));
        verify(mockLlmClient).generate(anyString(), eq(GenerationParams.forSummarization()));
        assertEquals("Краткое резюме диалога", session.getConversationSummary());
        assertFalse(session.isSummarizing());
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldResetFlagOnException() {
        when(mockLlmClient.generate(anyString(), eq(GenerationParams.forSummarization())))
                .thenThrow(new RuntimeException("Сбой модели"));

        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        session.checkAndSummarizeIfNeeded();

        // Флаг должен быть сброшен в блоке finally, несмотря на исключение
        assertFalse(session.isSummarizing());
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldNotTriggerWhenAlreadySummarizing() {
        // Устанавливаем isSummarizing = true через рефлексию
        try {
            var field = ChatSession.class.getDeclaredField("isSummarizing");
            field.setAccessible(true);
            field.set(session, true);
        } catch (Exception e) {
            fail("Не удалось установить isSummarizing: " + e.getMessage());
        }

        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        session.checkAndSummarizeIfNeeded();

        // submitInferenceTask НЕ должен быть вызван
        verify(mockLlmClient, never()).submitInferenceTask(any(Runnable.class));
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldTrimHistoryAfterSuccess() {
        when(mockLlmClient.generate(anyString(), eq(GenerationParams.forSummarization())))
                .thenReturn("Резюме");

        // Добавляем 20 сообщений
        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        assertEquals(20, session.getHistory().size());

        session.checkAndSummarizeIfNeeded();

        // После суммаризации: осталось только RECENT_WINDOW_SIZE (15) сообщений
        assertEquals(ChatSession.RECENT_WINDOW_SIZE, session.getHistory().size());
        // Первые 5 удалены, остались сообщения 5..19
        assertEquals("Сообщение 5", session.getHistory().get(0).content());
        assertEquals("Сообщение 19", session.getHistory().get(14).content());
        assertEquals("Резюме", session.getConversationSummary());
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldNotTrimHistoryOnError() {
        when(mockLlmClient.generate(anyString(), eq(GenerationParams.forSummarization())))
                .thenThrow(new RuntimeException("Сбой"));

        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }

        session.checkAndSummarizeIfNeeded();

        // При ошибке история НЕ обрезается — все 20 сообщений остаются
        assertEquals(20, session.getHistory().size());
        assertEquals("", session.getConversationSummary());
    }
}
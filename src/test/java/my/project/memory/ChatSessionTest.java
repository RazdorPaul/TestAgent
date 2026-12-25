package my.project.memory;

import my.project.model.GenerationParams;
import my.project.model.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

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
        Thread.sleep(100);

        verify(mockLlmClient, never()).generate(anyString(), any(GenerationParams.class));
        assertEquals("", session.getConversationSummary());
        assertFalse(session.isSummarizing()); // Проверка, что флаг не застрял
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldTriggerAtThreshold() throws InterruptedException {
        when(mockLlmClient.generate(anyString(), eq(GenerationParams.forSummarization())))
                .thenReturn("Краткое резюме диалога");

        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        session.checkAndSummarizeIfNeeded();

        verify(mockLlmClient, timeout(2000).times(1))
                .generate(anyString(), eq(GenerationParams.forSummarization()));

        Thread.sleep(200);
        assertEquals("Краткое резюме диалога", session.getConversationSummary());
        assertFalse(session.isSummarizing()); // Флаг должен быть сброшен
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldResetFlagOnException() throws InterruptedException {
        // Имитируем ошибку в потоке суммаризации
        when(mockLlmClient.generate(anyString(), eq(GenerationParams.forSummarization())))
                .thenThrow(new RuntimeException("Сбой модели"));

        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        session.checkAndSummarizeIfNeeded();

        // Ждём выполнения фонового потока
        Thread.sleep(300);

        // Флаг должен быть сброшен в блоке finally, несмотря на исключение
        assertFalse(session.isSummarizing());
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldNotTriggerConcurrently() throws InterruptedException {
        CountDownLatch insideGenerate = new CountDownLatch(1);
        when(mockLlmClient.generate(anyString(), eq(GenerationParams.forSummarization()))).thenAnswer(invocation -> {
            insideGenerate.countDown();
            Thread.sleep(500); // Имитируем долгую генерацию
            return "Резюме";
        });

        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }

        // Первый вызов запускает суммаризацию
        session.checkAndSummarizeIfNeeded();
        assertTrue(insideGenerate.await(2, TimeUnit.SECONDS));

        // Добавляем ещё сообщений и вызываем снова
        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + (20 + i));
        }
        session.checkAndSummarizeIfNeeded();

        // generate должен быть вызван только 1 раз, так как isSummarizing = true
        verify(mockLlmClient, timeout(2000).times(1))
                .generate(anyString(), eq(GenerationParams.forSummarization()));
    }
}
package my.project.memory;

import my.project.model.GenerationParams;
import my.project.model.LlmClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

@ExtendWith(MockitoExtension.class)
class ChatSessionTest {

    @Mock
    private LlmClient mockLlmService;

    private ChatSession session;

    @BeforeEach
    void setUp() {
        session = new ChatSession(mockLlmService);
    }

    @Test
    void addUserMessage_shouldAddToHistory() {
        session.addUserMessage("Привет");
        assertEquals(1, session.getHistory().size());
        assertEquals("Привет", session.getHistory().getFirst().content());
        assertTrue(session.getHistory().getFirst().isUser());
    }

    @Test
    void addAssistantMessage_shouldAddNormalResponse() {
        session.addAssistantMessage("Здравствуйте");
        assertEquals(1, session.getHistory().size());
        assertFalse(session.getHistory().getFirst().isUser());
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
    void addAssistantMessage_shouldSkipErrors() {
        session.addAssistantMessage("Ошибка генерации: timeout");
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
        // Устанавливаем резюме через рефлексию (поле приватное)
        var field = ChatSession.class.getDeclaredField("conversationSummary");
        field.setAccessible(true);
        field.set(session, "Пользователь Павел, Java-разработчик.");

        String prompt = session.buildPrompt();
        assertTrue(prompt.contains("КОНТЕКСТ ПРЕДЫДУЩЕГО ДИАЛОГА"));
        assertTrue(prompt.contains("Пользователь Павел"));
    }

    @Test
    void buildPrompt_withEmptyHistory_shouldContainOnlySystemInstruction() {
        String prompt = session.buildPrompt();
        assertTrue(prompt.contains("<|im_start|>system"));
        assertTrue(prompt.contains("<|im_start|>assistant\n"));
        // Нет пользовательских сообщений
        assertFalse(prompt.contains("<|im_start|>user"));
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
        // Добавляем 19 сообщений — меньше триггера (20)
        for (int i = 0; i < 19; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        session.checkAndSummarizeIfNeeded();
        // Даём немного времени на случай, если что-то запустится
        Thread.sleep(100);
        // generate НЕ должен был вызваться
        verify(mockLlmService, never()).generate(anyString(), any(GenerationParams.class));
        // Резюме пустое
        assertEquals("", session.getConversationSummary());
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldTriggerAtThreshold() throws InterruptedException {
        // Мокаем generate, чтобы вернуть фиктивное резюме
        when(mockLlmService.generate(anyString(), any(GenerationParams.class)))
                .thenReturn("Краткое резюме диалога");

        // Добавляем 20 сообщений — ровно триггер
        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }
        session.checkAndSummarizeIfNeeded();

        // Ждём, пока фоновый поток завершится
        // Используем verify с таймаутом — он сам подождёт
        verify(mockLlmService, timeout(2000).times(1))
                .generate(anyString(), eq(GenerationParams.forSummarization()));

        // Даём время на обновление conversationSummary
        Thread.sleep(200);
        assertEquals("Краткое резюме диалога", session.getConversationSummary());
    }

    @Test
    void checkAndSummarizeIfNeeded_shouldNotTriggerConcurrently() throws InterruptedException {
        // Мокаем generate с задержкой, чтобы имитировать долгую суммаризацию
        CountDownLatch insideGenerate = new CountDownLatch(1);
        when(mockLlmService.generate(anyString(), any(GenerationParams.class))).thenAnswer(invocation -> {
            insideGenerate.countDown();
            Thread.sleep(500); // Имитируем долгую генерацию
            return "Резюме";
        });

        // Добавляем 20 сообщений
        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + i);
        }

        // Первый вызов — должен запустить суммаризацию
        session.checkAndSummarizeIfNeeded();
        // Ждём, пока поток внутри generate
        assertTrue(insideGenerate.await(2, TimeUnit.SECONDS));

        // Добавляем ещё 20 сообщений
        for (int i = 0; i < 20; i++) {
            session.addUserMessage("Сообщение " + (20 + i));
        }

        // Второй вызов — НЕ должен запустить новую суммаризацию (isSummarizing = true)
        session.checkAndSummarizeIfNeeded();

        // В итоге generate должен быть вызван только 1 раз
        verify(mockLlmService, timeout(2000).times(1))
                .generate(anyString(), any(GenerationParams.class));
    }
}
package my.project.memory;

import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import my.project.model.GenerationParams;
import my.project.model.LlmClient;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Slf4j
public class ChatSession {

    public static final int RECENT_WINDOW_SIZE = 15;
    public static final int SUMMARIZE_TRIGGER = 20;

    /**
     * История диалога. Потокобезопасная коллекция — запись происходит из UI-потока,
     * чтение из фонового потока (суммаризация) и UI-потока (buildPrompt).
     * CopyOnWriteArrayList оптимизирован для частого чтения и редкой записи.
     */
    private final List<Message> history = Collections.synchronizedList(new ArrayList<>());

    @Getter
    private String conversationSummary = "";

    /**
     * Флаг активной суммаризации. Volatile — читается из UI-потока и фонового потока суммаризации.
     * Предотвращает повторный запуск суммаризации, пока предыдущая не завершена.
     */
    private volatile boolean isSummarizing = false;

    /**
     * Счётчик сообщений с момента последней суммаризации. Volatile — инкрементируется из UI-потока,
     * сбрасывается из фонового потока суммаризации.
     */
    private volatile int messagesSinceLastSummary = 0;;
    private final LlmClient llmClient;

    public ChatSession(LlmClient llmClient) {
        this.llmClient = llmClient;
    }

    public void addUserMessage(String content) {
        history.add(new Message(content, true));
        messagesSinceLastSummary++;
    }

    public void addAssistantMessage(String content) {
        if (content == null || content.isEmpty()) {
            return;
        }
        history.add(new Message(content, false));
    }

    public String buildPrompt() {
        StringBuilder prompt = new StringBuilder();
        prompt.append("<|im_start|>system\n");
        prompt.append("Ты полезный ИИ-ассистент. Давай полные ответы на русском языке.\n");
        if (!conversationSummary.isEmpty()) {
            prompt.append("\nКОНТЕКСТ ПРЕДЫДУЩЕГО ДИАЛОГА (краткое резюме):\n");
            prompt.append(conversationSummary);
        }
        prompt.append("<|im_end|>\n");

        int startIndex;
        List<Message> historySnapshot;
        synchronized (history) {
            startIndex = Math.max(0, history.size() - RECENT_WINDOW_SIZE);
            historySnapshot = new ArrayList<>(history.subList(startIndex, history.size()));
        }
        for (Message msg : historySnapshot) {
            String role = msg.isUser() ? "user" : "assistant";
            prompt.append("<|im_start|>").append(role).append("\n")
                    .append(msg.content())
                    .append("<|im_end|>\n");
        }
        prompt.append("<|im_start|>assistant\n");
        return prompt.toString();
    }

    public void checkAndSummarizeIfNeeded() {
        if (messagesSinceLastSummary >= SUMMARIZE_TRIGGER && !isSummarizing) {
            isSummarizing = true;
            int safeWindow;
            int removeCount;
            List<Message> toSummarize;
            synchronized (history) {
                safeWindow = Math.min(history.size(), RECENT_WINDOW_SIZE);
                removeCount = history.size() - safeWindow;
                // Копируем сообщения для суммаризации — они будут удалены из истории после успеха
                toSummarize = new ArrayList<>(history.subList(0, removeCount));
            }
            String summarizePrompt = buildSummarizePrompt(toSummarize);

            // Отправляем суммаризацию в тот же executor, что и генерацию.
            // Это гарантирует, что суммаризация не запустится параллельно с основной генерацией —
            // llama.cpp не потокобезопасен, одновременный вызов приведёт к UB/крашу.
            llmClient.submitInferenceTask(() -> {
                try {
                    String summary = llmClient.generate(summarizePrompt, GenerationParams.forSummarization());
                    conversationSummary = summary;
                    // Обрезаем историю: удаляем сообщения, которые уже ушли в резюме
                    synchronized (history) {
                        history.subList(0, removeCount).clear();
                    }
                    messagesSinceLastSummary = 0;
                    log.info("Резюме диалога обновлено, история обрезана на {} сообщений", removeCount);
                } catch (Exception e) {
                    log.error("Ошибка суммаризации диалога", e);
                } finally {
                    // Гарантированно сбрасываем флаг, даже если произошло исключение
                    isSummarizing = false;
                }
            });
        }
    }

    private String buildSummarizePrompt(List<Message> oldMessages) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("<|im_start|>system\n");
        prompt.append("Ты — помощник, который сжимает диалог в короткое резюме. ");
        prompt.append("Сохраняй ключевые факты: имя пользователя, его предпочтения, ");
        prompt.append("обсуждаемые темы, важные решения. Пиши кратко, 3-5 предложений, на русском языке.");
        prompt.append("<|im_end|>\n");

        if (!conversationSummary.isEmpty()) {
            prompt.append("Предыдущее резюме: ").append(conversationSummary).append("\n\n");
        }

        prompt.append("Новые сообщения диалога:\n");
        for (Message msg : oldMessages) {
            String role = msg.isUser() ? "Пользователь" : "Ассистент";
            prompt.append(role).append(": ").append(msg.content()).append("\n");
        }
        prompt.append("\nОбнови резюме, добавив новую информацию:");
        prompt.append("<|im_start|>assistant\n");
        return prompt.toString();
    }

    /**
     * Возвращает неизменяемое представление истории диалога.
     * Защита от случайной модификации истории извне.
     *
     * @return список сообщений (нельзя добавить/удалить элементы)
     */
    public List<Message> getHistory() {
        return Collections.unmodifiableList(history);
    }

    /**
     * Геттер для флага суммаризации.
     * Нужен для тестирования, чтобы убедиться, что флаг корректно сбрасывается после завершения или ошибки.
     */
    public boolean isSummarizing() {
        return isSummarizing;
    }

    public record Message(String content, boolean isUser) {}
}
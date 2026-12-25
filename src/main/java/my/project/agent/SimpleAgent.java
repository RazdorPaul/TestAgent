package my.project.agent;

import lombok.extern.slf4j.Slf4j;
import my.project.config.AppConfig;
import my.project.memory.ChatSession;
import my.project.model.LlmClient;

/**
 * Простой агент — оркестрирует диалог без использования инструментов.
 *
 * Что делает (по шагам):
 * 1. Принимает ввод пользователя через processInput()
 * 2. Сохраняет сообщение в историю (через ChatSession — Memory Layer)
 * 3. Строит промпт из истории с учётом окна и резюме (через ChatSession.buildPrompt())
 * 4. Запускает стриминг-генерацию через LlmClient
 * 5. Перенаправляет токены в callback (для UI)
 * 6. По завершении сохраняет ответ в историю и проверяет, нужна ли суммаризация
 *
 * Что НЕ делает:
 * - Не знает про UI (JavaFX) — только про LlmClient и ChatSession
 * - Не использует инструменты (это задача ReActAgent в будущем)
 * - Не управляет потоками — делегирует это LlmClient
 *
 * Взаимодействие со слоями:
 * - Presenter вызывает processInput(userInput, callback)
 * - Agent использует ChatSession (Memory) для истории и промптов
 * - Agent использует LlmClient (Model) для генерации
 * - Agent вызывает методы callback для связи с Presenter
 */
@Slf4j
public class SimpleAgent implements Agent {

    private final LlmClient llmClient;
    private final ChatSession session;
    private final AppConfig config;

    /**
     * Создаёт агента с нужными зависимостями.
     *
     * @param llmClient клиент модели (LlamaCppClient, OllamaClient и т.д.)
     * @param session   хранилище истории диалога (Memory Layer)
     * @param config    конфигурация приложения (параметры генерации, системный промпт)
     */
    public SimpleAgent(LlmClient llmClient, ChatSession session, AppConfig config) {
        this.llmClient = llmClient;
        this.session = session;
        this.config = config;
    }

    /**
     * Обработать ввод пользователя и начать генерацию ответа.
     *
     * Как работает (по шагам):
     * 1. Сохраняет сообщение пользователя в историю (session.addUserMessage)
     * 2. Сбрасывает флаг отмены (на случай, если предыдущая генерация была отменена)
     * 3. Строит промпт из истории (session.buildPrompt)
     * 4. Запускает стриминг через llmClient.generateStream
     * 5. Для каждого токена вызывает callback.onToken (стриминг в UI)
     * 6. По завершении:
     *    - сохраняет ответ в историю (session.addAssistantMessage)
     *    - проверяет, нужна ли суммаризация (session.checkAndSummarizeIfNeeded)
     *    - вызывает callback.onComplete с финальным ответом
     *
     * @param userInput текст от пользователя
     * @param callback  интерфейс для получения ответов (токены, завершение, ошибка)
     */
    @Override
    public void processInput(String userInput, AgentCallback callback) {
        // 1. Сохраняем сообщение пользователя в историю
        session.addUserMessage(userInput);

        // 3. Строим промпт из истории (с учётом окна и резюме)
        String prompt = session.buildPrompt();

        // 4. Запоминаем последний partialText — он станет финальным ответом
        // generateStream передаёт накапливающийся текст, поэтому последний = финальный
        final String[] lastText = {""};

        // 3. Запускаем стриминг-генерацию (resetCancel вызывается внутри executor)
        llmClient.generateStream(
                prompt,
                config.generationParams(),
                // onToken: вызывается для каждого нового токена
                (partialText) -> {
                    lastText[0] = partialText; // Запоминаем для onComplete
                    try {
                        callback.onToken(partialText);
                    } catch (Exception e) {
                        log.error("Ошибка в callback.onToken", e);
                    }
                },
                // onComplete: вызывается по успешному завершении генерации
                () -> {
                    try {
                        String finalResponse = lastText[0];

                        // Сохраняем ответ в историю
                        session.addAssistantMessage(finalResponse);

                        // Проверяем, не пора ли сжать старую часть истории
                        session.checkAndSummarizeIfNeeded();

                        // Передаём финальный ответ в Presenter
                        callback.onComplete(finalResponse);
                    } catch (Exception e) {
                        log.error("Ошибка в onComplete", e);
                        callback.onError("Ошибка обработки ответа: " + e.getMessage());
                    }
                },
                // onCancelled: вызывается при отмене пользователем — НЕ сохраняем частичный ответ
                () -> {
                    log.info("Генерация отменена пользователем");
                    callback.onCancelled();
                },
                // onError: вызывается при ошибке генерации — НЕ сохраняем в историю
                (errorMessage) -> {
                    log.error("Ошибка генерации: {}", errorMessage);
                    callback.onError(errorMessage);
                }
        );
    }

    /**
     * Отменить текущую генерацию.
     * Вызывается, когда пользователь нажимает кнопку "Стоп".
     *
     * Как работает:
     * - Устанавливает флаг отмены в LlmClient
     * - Поток генерации сам проверит флаг и завершится
     * - onComplete всё равно вызовется — Presenter разблокирует UI
     */
    @Override
    public void cancel() {
        llmClient.cancel();
    }
}
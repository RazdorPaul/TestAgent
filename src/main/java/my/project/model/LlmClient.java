package my.project.model;

import java.util.function.Consumer;

/**
 * Абстракция над LLM-клиентом.
 * Реализации: LlamaCppClient (локально), OllamaClient, OpenAiClient и т.д.
 */
public interface LlmClient {

    /**
     * Инициализация клиента (загрузка модели, подключение к API).
     */
    void initialize();

    /**
     * Синхронная генерация — возвращает полный текст.
     * Для служебных задач (суммаризация).
     */
    String generate(String prompt, GenerationParams params);

    /**
     * Асинхронная потоковая генерация.
     *
     * @param prompt       промпт для модели
     * @param params       параметры генерации
     * @param onToken      вызывается при каждом новом токене (накапливающийся текст)
     * @param onComplete   вызывается по успешному завершению генерации
     * @param onCancelled  вызывается, если генерация была отменена пользователем (вместо onComplete)
     * @param onError      вызывается при ошибке генерации (вместо onComplete)
     */
    void generateStream(String prompt, GenerationParams params,
                        Consumer<String> onToken, Runnable onComplete,
                        Runnable onCancelled, Consumer<String> onError);

    /**
     * Отправить задачу в очередь инференса.
     * Используется для безопасного выполнения любых задач, связанных с моделью
     * (генерация, суммаризация и т.д.). Гарантирует, что задачи выполняются
     * последовательно, без конфликтов за нативные ресурсы llama.cpp.
     *
     * @param task задача для выполнения
     */
    void submitInferenceTask(Runnable task);

    void close();

    /**
     * Отмена текущей генерации.
     */
    void cancel();

    /**
     * Сброс флага отмены перед новой генерацией.
     */
    void resetCancel();
}
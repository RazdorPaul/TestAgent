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
     * @param onComplete   вызывается по успешному завершении генерации
     * @param onError      вызывается при ошибке генерации (вместо onComplete)
     */
    void generateStream(String prompt,
                        GenerationParams params,
                        Consumer<String> onToken,
                        Runnable onComplete,
                        Consumer<String> onError);

    /**
     * Отмена текущей генерации.
     */
    void cancel();

    /**
     * Сброс флага отмены перед новой генерацией.
     */
    void resetCancel();

    /**
     * Освобождение ресурсов (закрытие модели).
     */
    void close();
}
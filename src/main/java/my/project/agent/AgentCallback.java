package my.project.agent;

/**
 * Callback для получения ответов от агента.
 *
 * Как работает:
 * - Presenter создаёт реализацию этого интерфейса и передаёт в agent.processInput()
 * - Agent вызывает методы callback по мере генерации ответа
 * - Все методы вызываются из фонового потока — Presenter должен сам переключаться в UI-поток
 *
 * Жизненный цикл:
 * 1. onToken() — вызывается многократно, по мере поступления токенов
 * 2. onComplete() — вызывается ОДИН раз в конце, с финальным ответом
 *    ИЛИ
 * 2. onError() — вызывается ОДИН раз при ошибке (вместо onComplete)
 */
public interface AgentCallback {

    /**
     * Пришёл новый токен ответа.
     *
     * @param accumulatedText накапливающийся текст (весь ответ от начала до текущего токена).
     *                        UI просто делает setText(accumulatedText) — не нужно конкатенировать.
     */
    void onToken(String accumulatedText);

    /**
     * Генерация завершена успешно.
     *
     * @param finalResponse финальный текст ответа. Используется для:
     *                      - сохранения в историю (Memory)
     *                      - решения, показывать ли пузырь в UI (если ответ пустой — не показываем)
     */
    void onComplete(String finalResponse);

    /**
     * Произошла ошибка во время генерации.
     *
     * @param message человекочитаемое описание ошибки
     */
    void onError(String message);
}
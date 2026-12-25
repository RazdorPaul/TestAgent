package my.project.agent;

/**
 * Абстракция агента — оркестратора диалога.
 * Реализации: SimpleAgent (просто отвечает), ReActAgent (с инструментами) и т.д.
 */
public interface Agent {

    /**
     * Обработать ввод пользователя и начать генерацию ответа.
     */
    void processInput(String userInput, AgentCallback callback);

    /**
     * Отменить текущую генерацию.
     */
    void cancel();
}
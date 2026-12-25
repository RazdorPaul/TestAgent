package my.project.presenter;

import javafx.application.Platform;
import lombok.extern.slf4j.Slf4j;
import my.project.agent.Agent;
import my.project.agent.AgentCallback;
import my.project.model.LlmClient;
import my.project.ui.ChatView;

import java.util.function.Consumer;

/**
 * Presenter чата — посредник между View (UI) и Agent (бизнес-логика).
 *
 * Что делает:
 * 1. Инициализирует модель (через LlmClient) при старте приложения
 * 2. Перенаправляет события от View к Agent (ввод пользователя → agent.processInput)
 * 3. Перенаправляет события от Agent к View (токены → view.updateAiBubble)
 * 4. Управляет состоянием UI (loading state) через view.setLoadingState
 * 5. Переключает потоки: Agent работает в фоне, UI-обновления — в JavaFX Application Thread
 *
 * Что НЕ делает:
 * - Не знает про JavaFX-компоненты (Label, VBox, ScrollPane)
 * - Не хранит историю сообщений (это делает ChatSession в Memory Layer)
 * - Не строит промпты (это делает Agent + ChatSession)
 * - Не взаимодействует с моделью напрямую (это делает Agent через LlmClient)
 *
 * Тестируемость:
 * - uiExecutor позволяет подменить Platform.runLater в тестах на синхронный вызов
 * - View и Agent мокаются — Presenter тестируется изолированно
 */
@Slf4j
public class ChatPresenter {

    private final ChatView view;
    private final Agent agent;
    private final LlmClient llmClient;

    /**
     * Исполнитель задач в UI-потоке.
     * По умолчанию — Platform::runLater (JavaFX).
     * В тестах подменяется на Runnable::run для синхронного выполнения.
     */
    private final Consumer<Runnable> uiExecutor;

    /**
     * Основной конструктор — для продакшена.
     * Использует Platform.runLater для переключения в UI-поток.
     */
    public ChatPresenter(ChatView view, Agent agent, LlmClient llmClient) {
        this(view, agent, llmClient, Platform::runLater);
    }

    /**
     * Конструктор для тестов — позволяет подменить uiExecutor.
     */
    ChatPresenter(ChatView view, Agent agent, LlmClient llmClient, Consumer<Runnable> uiExecutor) {
        this.view = view;
        this.agent = agent;
        this.llmClient = llmClient;
        this.uiExecutor = uiExecutor;

        // Регистрируем Presenter как слушателя событий View
        view.setListener(new ChatView.Listener() {
            @Override
            public void onUserInput(String text) {
                handleUserInput(text);
            }

            @Override
            public void onStopRequested() {
                handleStop();
            }
        });
    }

    /**
     * Инициализировать модель (загрузить в память/GPU).
     * Вызывается из MainApp после создания Presenter.
     *
     * Как работает:
     * 1. Устанавливает loading state (UI показывает "Загрузка модели...")
     * 2. Запускает загрузку в отдельном потоке (не блокирует UI)
     * 3. При успехе — снимает loading state (UI разблокируется)
     * 4. При ошибке — показывает ошибку через view.showError
     */
    public void initializeModel() {
        view.setLoadingState(true);
        new Thread(() -> {
            try {
                llmClient.initialize();
                uiExecutor.accept(() -> {
                    view.setLoadingState(false);
                    log.info("Модель загружена, UI разблокирован");
                });
            } catch (Exception e) {
                log.error("Не удалось загрузить модель", e);
                uiExecutor.accept(() -> view.showError("Ошибка загрузки модели: " + e.getMessage()));
            }
        }).start();
    }

    /**
     * Освободить ресурсы (закрыть модель).
     * Вызывается из MainApp при закрытии приложения.
     */
    public void shutdown() {
        llmClient.close();
    }

    /**
     * Обработать ввод пользователя.
     *
     * Как работает (по шагам):
     * 1. Показывает сообщение пользователя в UI (view.showUserMessage)
     * 2. Создаёт пустой пузырь для ответа (view.prepareAiBubble)
     * 3. Устанавливает loading state (блокирует ввод, показывает "Генерация...")
     * 4. Делегирует Agent'у — тот строит промпт, вызывает модель, стримит токены
     */
    private void handleUserInput(String text) {
        view.showUserMessage(text);
        view.prepareAiBubble();
        view.setLoadingState(true);

        agent.processInput(text, createCallback());
    }

    /**
     * Обработать запрос на отмену генерации.
     * Делегирует Agent'у — тот установит флаг отмены в LlmClient.
     */
    private void handleStop() {
        agent.cancel();
    }

    /**
     * Создать callback для получения ответов от Agent.
     *
     * Как работает:
     * - onToken: переключается в UI-поток и обновляет пузырь
     * - onComplete: переключается в UI-поток, завершает пузырь, снимает loading state
     * - onError: переключается в UI-поток, показывает ошибку, снимает loading state
     *
     * Все переключения потоков — через uiExecutor (в тестах синхронно, в продакшене — Platform.runLater).
     */
    private AgentCallback createCallback() {
        return new AgentCallback() {
            @Override
            public void onToken(String accumulatedText) {
                uiExecutor.accept(() -> view.updateAiBubble(accumulatedText));
            }

            @Override
            public void onComplete(String finalResponse) {
                uiExecutor.accept(() -> {
                    view.completeAiBubble(finalResponse);
                    view.setLoadingState(false);
                });
            }

            @Override
            public void onCancelled() {
                uiExecutor.accept(() -> {
                    // Пустой ответ → view удалит пузырь (см. ChatController.completeAiBubble)
                    view.completeAiBubble("");
                    view.setLoadingState(false);
                });
            }

            @Override
            public void onError(String message) {
                uiExecutor.accept(() -> {
                    view.showError(message);
                    view.setLoadingState(false);
                });
            }
        };
    }
}
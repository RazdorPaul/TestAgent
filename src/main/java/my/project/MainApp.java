package my.project;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import lombok.extern.slf4j.Slf4j;
import my.project.agent.SimpleAgent;
import my.project.config.AppConfig;
import my.project.memory.ChatSession;
import my.project.model.LlamaCppClient;
import my.project.model.LlmClient;
import my.project.presenter.ChatPresenter;
import my.project.services.ChatController;

/**
 * Точка входа в приложение.
 *
 * Создаёт и связывает все компоненты архитектуры:
 * - View (ChatController) — JavaFX UI
 * - Agent (SimpleAgent) — оркестратор диалога
 * - Presenter (ChatPresenter) — посредник между View и Agent
 * - Model (LlamaCppClient) — клиент для локальной модели через llama.cpp
 * - Memory (ChatSession) — хранение истории диалога
 *
 * Архитектура — MVP (Model-View-Presenter):
 *   View ←→ Presenter ←→ Agent ←→ Model
 *                              ↕
 *                           Memory
 */
@Slf4j
public class MainApp extends Application {

    /**
     * Presenter чата — хранится для вызова shutdown() при закрытии приложения.
     * Освобождает ресурсы модели (закрывает LlmClient).
     */
    private ChatPresenter presenter;

    /**
     * Точка входа JavaFX.
     * Создаёт все компоненты, связывает их, показывает окно и запускает загрузку модели.
     *
     * @param primaryStage главное окно приложения
     */
    @Override
    public void start(Stage primaryStage) {
        // Читаем путь к модели из config.properties (пока единственный способ узнать реальный путь)
        String modelPath = loadModelPathFromProperties();

        // Загружаем остальную конфигурацию из дефолтов
        // В будущем — из config.json через ConfigLoader
        AppConfig config = AppConfig.defaults().withModelPath(modelPath);

        // Создаём компоненты нижних слоёв
        LlmClient llmClient = new LlamaCppClient(config.modelPath());
        ChatSession session = new ChatSession(llmClient);
        SimpleAgent agent = new SimpleAgent(llmClient, session, config);

        // Создаём UI и Presenter
        ChatController view = new ChatController();
        presenter = new ChatPresenter(view, agent, llmClient);

        // Создаём и показываем окно
        Scene scene = new Scene(view.getRoot(), 800, 600);
        primaryStage.setTitle("Локальный ИИ-ассистент");
        primaryStage.setScene(scene);
        primaryStage.show();

        // Запускаем загрузку модели (асинхронно, не блокирует UI)
        presenter.initializeModel();
    }

    /**
     * Загружает путь к модели из config.properties.
     * Ищет файл в classpath (src/main/resources), затем в текущей директории.
     * Если файл не найден, использует запасной путь из предыдущих логов.
     *
     * @return путь к файлу модели
     */
    private String loadModelPathFromProperties() {
        java.util.Properties props = new java.util.Properties();

        // 1. Пытаемся загрузить из classpath (стандартное место для ресурсов)
        try (java.io.InputStream is = MainApp.class.getClassLoader().getResourceAsStream("config.properties")) {
            if (is != null) {
                props.load(is);
                String path = props.getProperty("model.path");
                if (path != null && !path.isEmpty()) {
                    log.info("Путь к модели загружен из classpath: {}", path);
                    return path;
                }
            }
        } catch (java.io.IOException e) {
            log.warn("Ошибка чтения config.properties из classpath", e);
        }

        // 2. Пытаемся загрузить из текущей директории (для обратной совместимости)
        try (java.io.InputStream is = new java.io.FileInputStream("config.properties")) {
            props.load(is);
            String path = props.getProperty("model.path");
            if (path != null && !path.isEmpty()) {
                log.info("Путь к модели загружен из текущей директории: {}", path);
                return path;
            }
        } catch (java.io.IOException e) {
            log.warn("Ошибка чтения config.properties из текущей директории", e);
        }

        // 3. Запасной вариант (fallback), если файл вообще нигде не найден
        String fallbackPath = "/home/kaiser15/models/qwen2.5-1.5b-instruct-q4_0.gguf";
        log.warn("config.properties не найден или не содержит model.path. Используем запасной путь: {}", fallbackPath);
        return fallbackPath;
    }

    /**
     * Вызывается JavaFX при закрытии приложения.
     * Освобождает ресурсы модели через presenter.shutdown().
     */
    @Override
    public void stop() {
        if (presenter != null) {
            presenter.shutdown();
        }
    }

    /**
     * Стандартный main-метод JavaFX-приложения.
     * Запускает JavaFX runtime, который в итоге вызовет start().
     *
     * @param args аргументы командной строки (передаются в JavaFX)
     */
    public static void main(String[] args) {
        launch(args);
    }
}
package my.project;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import my.project.services.ChatController;

import java.io.InputStream;
import java.util.Properties;

import lombok.extern.slf4j.Slf4j;

@Slf4j
public class MainApp extends Application {

    // Метод для чтения пути из config.properties
    private String getModelPath() {
        Properties props = new Properties();
        try (InputStream is = getClass().getResourceAsStream("/config.properties")) {
            if (is != null) {
                props.load(is);
                return props.getProperty("model.path", "models/model.gguf");
            }
        } catch (Exception e) {
            log.error("Не удалось загрузить config.properties", e);
        }
        return "models/model.gguf"; // Запасной вариант, если файл не найден
    }

    @Override
    public void start(Stage primaryStage) {
        // Создаем контроллер, который сразу загрузит модель
        ChatController controller = new ChatController(getModelPath());

        Scene scene = new Scene(controller.getRoot(), 900, 700);

        //scene.getStylesheets().add(getClass().getResource("/dark-theme.css").toExternalForm());

        primaryStage.setTitle("Local Qwen Chat");
        primaryStage.setScene(scene);

        // Обработка закрытия окна для освобождения памяти модели
        primaryStage.setOnCloseRequest(e -> {
            controller.getLlmService().shutdown();
        });

        primaryStage.show();
    }

    public static void main(String[] args) {
        // Перехватываем все необработанные исключения
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            // Используем SLF4J напрямую, так как @Slf4j не работает в static контексте
            org.slf4j.LoggerFactory.getLogger(MainApp.class)
                    .error("Критическая ошибка в потоке {}", thread.getName(), throwable);
            System.err.println("Произошла критическая ошибка. Подробности в logs/application.log");
        });
        launch(args);
    }
}
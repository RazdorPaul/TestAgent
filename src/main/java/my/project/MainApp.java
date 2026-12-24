package my.project;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.stage.Stage;
import my.project.services.ChatController;

public class MainApp extends Application {

    // Путь из вашего TestAgent
    private static final String MODEL_PATH = "/home/kaiser15/models/qwen2.5-1.5b-instruct-q4_0.gguf";

    @Override
    public void start(Stage primaryStage) {
        // Создаем контроллер, который сразу загрузит модель
        ChatController controller = new ChatController(MODEL_PATH);

        Scene scene = new Scene(controller.getRoot(), 900, 700);

        // Темная тема для стиля "как у AI" (опционально)
        // scene.getStylesheets().add(getClass().getResource("/dark-theme.css").toExternalForm());

        primaryStage.setTitle("Local Qwen Chat");
        primaryStage.setScene(scene);

        // Обработка закрытия окна для освобождения памяти модели
        primaryStage.setOnCloseRequest(e -> {
            controller.getService().shutdown();
        });

        primaryStage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
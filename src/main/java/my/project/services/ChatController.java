package my.project.services;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.control.ScrollPane;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.util.ArrayList;
import java.util.List;

@Slf4j
public class ChatController {

    @Getter
    private final BorderPane root;
    private final VBox messagesContainer;  // Вместо ListView
    private final ScrollPane scrollPane;   // Добавляем ScrollPane
    private final TextField inputField;
    private final Button sendButton;
    private final Button stopButton;
    private final List<Message> history = new ArrayList<>(); // Храним всю переписку
    @Getter
    private final LlmService llmService;
    private boolean isGenerating = false;
    private Label currentAiLabel;


    public ChatController(String modelPath) {
        this.llmService = new LlmService(modelPath);

        try {
            llmService.initialize();
        } catch (Exception e) {
            log.error("Не удалось загрузить модель: {}", e.getMessage());
        }

        // Создаем контейнер для сообщений (VBox)
        messagesContainer = new VBox(10);
        messagesContainer.setPadding(new Insets(10));
        messagesContainer.setStyle("-fx-background-color: #f4f4f9;");
        messagesContainer.setFillWidth(true);

        // Оборачиваем в ScrollPane
        scrollPane = new ScrollPane(messagesContainer);
        scrollPane.setStyle("-fx-background-color: transparent;");
        scrollPane.setFitToWidth(true);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        inputField = new TextField();
        inputField.setPromptText("Спросите что-нибудь...");
        inputField.setPrefHeight(40);

        sendButton = new Button("Отправить");
        sendButton.setPrefWidth(100);
        sendButton.setStyle("-fx-background-color: #10a37f; -fx-text-fill: white;");

        stopButton = new Button("Стоп");
        stopButton.setPrefWidth(80);
        stopButton.setStyle("-fx-background-color: #ff4444; -fx-text-fill: white;");
        stopButton.setDisable(true); // По умолчанию неактивна
        stopButton.setOnAction(e -> handleStop());

        sendButton.setOnAction(e -> handleSend());
        inputField.setOnAction(e -> handleSend());

        HBox inputBox = new HBox(10, inputField, sendButton, stopButton);
        inputBox.setPadding(new Insets(10));
        inputBox.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-width: 1 0 0 0;");

        root = new BorderPane();
        root.setCenter(scrollPane);  // Используем ScrollPane вместо ListView
        root.setBottom(inputBox);
    }

    private void handleSend() {
        if (isGenerating) return;
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;

        // 1. Сохраняем сообщение пользователя в историю и показываем на экране
        Message userMessage = new Message(text, true);
        history.add(userMessage);
        messagesContainer.getChildren().add(createMessageBubble(userMessage));
        inputField.clear();
        scrollToBottom();

        isGenerating = true;
        sendButton.setDisable(true);
        sendButton.setText("Генерация...");
        stopButton.setDisable(false);
        llmService.resetCancelFlag();

        // 2. Создаем пустой "пузырь" для ответа ИИ
        VBox aiBubble = createMessageBubble(new Message("", false));
        messagesContainer.getChildren().add(aiBubble);

        // 3. Запоминаем ссылку на Label внутри этого пузыря
        currentAiLabel = (Label) aiBubble.getChildren().getFirst();
        scrollToBottom();

        // 4. Формируем промпт из ВСЕЙ истории переписки
        String prompt = buildPromptFromHistory();

        // 5. Запускаем генерацию
        llmService.generateAsync(
                prompt,
                (partialText) -> Platform.runLater(() -> {
                    // Просто обновляем текст в существующем Label! Никаких удалений.
                    if (currentAiLabel != null) {
                        currentAiLabel.setText(partialText);
                        scrollToBottom();
                    }
                }),
                () -> Platform.runLater(() -> {
                    isGenerating = false;
                    sendButton.setDisable(false);
                    sendButton.setText("Отправить");
                    stopButton.setDisable(true);
                    // СОХРАНЯЕМ ответ ИИ в историю, если он не пустой
                    if (currentAiLabel != null && !currentAiLabel.getText().isEmpty()) {
                        history.add(new Message(currentAiLabel.getText(), false));
                    }

                    // Если ответ был пустым (пользователь нажал Стоп сразу), удаляем пустой пузырь
                    if (currentAiLabel != null && currentAiLabel.getText().isEmpty()) {
                        messagesContainer.getChildren().removeLast();
                    }
                    currentAiLabel = null; // Очищаем ссылку после завершения
                })
        );
    }

    private void handleStop() {
        // Просто устанавливаем флаг отмены
        // Поток генерации сам завершится и разблокирует UI через onComplete
        llmService.cancelGeneration();
    }

    // Создаем пузырь сообщения
    private VBox createMessageBubble(Message message) {
        VBox bubble = new VBox();
        Label label = new Label(message.content());
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setStyle("-fx-font-size: 14px;");

        bubble.getChildren().add(label);
        bubble.setPadding(new Insets(10, 15, 10, 15));
        bubble.setMaxWidth(700);
        bubble.setStyle(message.isUser()
                ? "-fx-background-color: #0084ff; -fx-background-radius: 18; -fx-alignment: center-right;"
                : "-fx-background-color: #f0f0f0; -fx-background-radius: 18; -fx-alignment: center-left;"
        );

        if (message.isUser()) {
            label.setStyle("-fx-text-fill: white; -fx-font-size: 14px;");
        } else {
            label.setStyle("-fx-text-fill: #333; -fx-font-size: 14px;");
        }

        VBox.setMargin(bubble, message.isUser()
                ? new Insets(0, 0, 10, 100)
                : new Insets(0, 100, 10, 0)
        );

        return bubble;
    }

    private void scrollToBottom() {
        Platform.runLater(() -> scrollPane.setVvalue(1.0));
    }

    private String buildPromptFromHistory() {
        StringBuilder prompt = new StringBuilder();
        // Системная инструкция (всегда в начале)
        prompt.append("<|im_start|>system\nТы полезный ИИ-ассистент. Давай полные ответы на русском языке.<|im_end|>\n");

        // Добавляем все сообщения из истории по очереди
        for (Message msg : history) {
            if (msg.isUser()) {
                prompt.append("<|im_start|>user\n").append(msg.content()).append("<|im_end|>\n");
            } else {
                prompt.append("<|im_start|>assistant\n").append(msg.content()).append("<|im_end|>\n");
            }
        }

        // Финальная подсказка для ИИ, что сейчас его очередь отвечать
        prompt.append("<|im_start|>assistant\n");
        return prompt.toString();
    }

    private void showError(String msg) {
        Alert alert = new Alert(Alert.AlertType.ERROR, msg);
        alert.showAndWait();
    }

    public record Message(String content, boolean isUser) {}
}
package my.project.services;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.control.ScrollPane;

import java.util.ArrayList;

public class ChatController {

    private final BorderPane root;
    private final VBox messagesContainer;  // Вместо ListView
    private final ScrollPane scrollPane;   // Добавляем ScrollPane
    private final TextField inputField;
    private final Button sendButton;
    private final ObservableList<Message> messages;

    private final LlmService llmService;
    private boolean isGenerating = false;

    public ChatController(String modelPath) {
        this.messages = FXCollections.observableArrayList(new ArrayList<>());
        this.llmService = new LlmService(modelPath);

        try {
            llmService.initialize();
        } catch (Exception e) {
            showError("Не удалось загрузить модель: " + e.getMessage());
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

        sendButton.setOnAction(e -> handleSend());
        inputField.setOnAction(e -> handleSend());

        HBox inputBox = new HBox(10, inputField, sendButton);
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

        // Добавляем сообщение пользователя
        Message userMessage = new Message(text, true);
        messages.add(userMessage);
        messagesContainer.getChildren().add(createMessageBubble(userMessage));
        inputField.clear();
        scrollToBottom();

        isGenerating = true;
        sendButton.setDisable(true);
        sendButton.setText("Генерация...");

        String prompt = buildPrompt(text);

        llmService.generateAsync(
                prompt,
                (partialText) -> Platform.runLater(() -> {
                    // Обновляем последнее сообщение (AI)
                    Message aiMessage = new Message(partialText, false);

                    // Удаляем старое AI сообщение если есть
                    if (messages.size() > 0 && !messages.get(messages.size() - 1).isUser()) {
                        messages.remove(messages.size() - 1);
                        messagesContainer.getChildren().remove(messagesContainer.getChildren().size() - 1);
                    }

                    messages.add(aiMessage);
                    messagesContainer.getChildren().add(createMessageBubble(aiMessage));
                    scrollToBottom();
                }),
                () -> Platform.runLater(() -> {
                    isGenerating = false;
                    sendButton.setDisable(false);
                    sendButton.setText("Отправить");
                })
        );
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
        Platform.runLater(() -> {
            double contentHeight = messagesContainer.getHeight();
            scrollPane.setVvalue(1.0);
        });
    }

    private String buildPrompt(String userText) {
        return "<|im_start|>system\nТы полезный ИИ-ассистент. Давай полные ответы на русском языке.<|im_end|>\n" +
                "<|im_start|>user\n" + userText + "<|im_end|>\n" +
                "<|im_start|>assistant\n";
    }

    private void showError(String msg) {
        Alert alert = new Alert(Alert.AlertType.ERROR, msg);
        alert.showAndWait();
    }

    public BorderPane getRoot() {
        return root;
    }

    public LlmService getService() {
        return llmService;
    }

    public record Message(String content, boolean isUser) {}
}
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
    // Параметры "умной памяти"
    private static final int RECENT_WINDOW_SIZE = 15;      // Сколько последних сообщений держать целиком
    private static final int SUMMARIZE_TRIGGER = 20;       // После скольких сообщений делать резюме
    private String conversationSummary = "";               // Сжатое резюме старой части диалога
    private boolean isSummarizing = false;                 // Флаг, чтобы не запустить суммаризацию дважды
    private int messagesSinceLastSummary = 0;              // Счётчик: сколько сообщений прошло с последнего резюме

    public ChatController(String modelPath) {
        this.llmService = new LlmService(modelPath);

        // Создаём UI сразу, не дожидаясь загрузки модели
        messagesContainer = new VBox(10);
        messagesContainer.setPadding(new Insets(10));
        messagesContainer.setStyle("-fx-background-color: #f4f4f9;");
        messagesContainer.setFillWidth(true);

        scrollPane = new ScrollPane(messagesContainer);
        scrollPane.setStyle("-fx-background-color: transparent;");
        scrollPane.setFitToWidth(true);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        inputField = new TextField();
        inputField.setPromptText("Спросите что-нибудь...");
        inputField.setPrefHeight(40);
        inputField.setDisable(true); // Блокируем ввод до загрузки модели

        sendButton = new Button("Отправить");
        sendButton.setPrefWidth(100);
        sendButton.setStyle("-fx-background-color: #10a37f; -fx-text-fill: white;");
        sendButton.setDisable(true); // Блокируем кнопку до загрузки

        stopButton = new Button("Стоп");
        stopButton.setPrefWidth(80);
        stopButton.setStyle("-fx-background-color: #ff4444; -fx-text-fill: white;");
        stopButton.setDisable(true);
        stopButton.setOnAction(e -> handleStop());

        sendButton.setOnAction(e -> handleSend());
        inputField.setOnAction(e -> handleSend());

        HBox inputBox = new HBox(10, inputField, sendButton, stopButton);
        inputBox.setPadding(new Insets(10));
        inputBox.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-width: 1 0 0 0;");

        root = new BorderPane();
        root.setCenter(scrollPane);
        root.setBottom(inputBox);

        // Добавляем индикатор загрузки
        Label loadingLabel = new Label("Загрузка модели...");
        loadingLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: #666;");
        messagesContainer.getChildren().add(loadingLabel);

        // Загружаем модель в отдельном потоке
        new Thread(() -> {
            try {
                llmService.initialize();
                Platform.runLater(() -> {
                    // Убираем индикатор загрузки
                    messagesContainer.getChildren().remove(loadingLabel);
                    // Разблокируем UI
                    inputField.setDisable(false);
                    sendButton.setDisable(false);
                    inputField.requestFocus();
                    log.info("Модель загружена, UI разблокирован");
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    loadingLabel.setText("Ошибка загрузки модели: " + e.getMessage());
                    loadingLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: red;");
                    log.error("Не удалось загрузить модель", e);
                });
            }
        }).start();
    }

    // Package-private конструктор для тестов (позволяет подменить LlmService)
    ChatController(LlmService llmService) {
        this.llmService = llmService;

        // Создаём UI сразу, не дожидаясь загрузки модели
        messagesContainer = new VBox(10);
        messagesContainer.setPadding(new Insets(10));
        messagesContainer.setStyle("-fx-background-color: #f4f4f9;");
        messagesContainer.setFillWidth(true);

        scrollPane = new ScrollPane(messagesContainer);
        scrollPane.setStyle("-fx-background-color: transparent;");
        scrollPane.setFitToWidth(true);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        inputField = new TextField();
        inputField.setPromptText("Спросите что-нибудь...");
        inputField.setPrefHeight(40);
        inputField.setDisable(true);

        sendButton = new Button("Отправить");
        sendButton.setPrefWidth(100);
        sendButton.setStyle("-fx-background-color: #10a37f; -fx-text-fill: white;");
        sendButton.setDisable(true);

        stopButton = new Button("Стоп");
        stopButton.setPrefWidth(80);
        stopButton.setStyle("-fx-background-color: #ff4444; -fx-text-fill: white;");
        stopButton.setDisable(true);
        stopButton.setOnAction(e -> handleStop());

        sendButton.setOnAction(e -> handleSend());
        inputField.setOnAction(e -> handleSend());

        HBox inputBox = new HBox(10, inputField, sendButton, stopButton);
        inputBox.setPadding(new Insets(10));
        inputBox.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-width: 1 0 0 0;");

        root = new BorderPane();
        root.setCenter(scrollPane);
        root.setBottom(inputBox);

        // Индикатор загрузки
        Label loadingLabel = new Label("Загрузка модели...");
        loadingLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: #666;");
        messagesContainer.getChildren().add(loadingLabel);

        // Загружаем модель в отдельном потоке
        new Thread(() -> {
            try {
                llmService.initialize();
                Platform.runLater(() -> {
                    messagesContainer.getChildren().remove(loadingLabel);
                    inputField.setDisable(false);
                    sendButton.setDisable(false);
                    inputField.requestFocus();
                    log.info("Модель загружена, UI разблокирован");
                });
            } catch (Exception e) {
                Platform.runLater(() -> {
                    loadingLabel.setText("Ошибка загрузки модели: " + e.getMessage());
                    loadingLabel.setStyle("-fx-font-size: 16px; -fx-text-fill: red;");
                    log.error("Не удалось загрузить модель", e);
                });
            }
        }).start();
    }

    private void handleSend() {
        if (isGenerating) return;
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;

        // 1. Сохраняем сообщение пользователя в историю и показываем на экране
        Message userMessage = new Message(text, true);
        history.add(userMessage);
        messagesSinceLastSummary++; // Увеличиваем счётчик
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
                    if (currentAiLabel != null) {
                        String responseText = currentAiLabel.getText();

                        // Сохраняем в историю ТОЛЬКО если это нормальный ответ, а не ошибка
                        if (!responseText.isEmpty() && !responseText.startsWith("Ошибка генерации")) {
                            history.add(new Message(responseText, false));
                        }

                        // Если ответ пустой — удаляем пузырь
                        if (responseText.isEmpty()) {
                            messagesContainer.getChildren().removeLast();
                        }
                    }
                    currentAiLabel = null; // Очищаем ссылку после завершения
                    // Проверяем, не пора ли сжать старую часть истории
                    checkAndSummarizeIfNeeded();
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

        // 1. Системная инструкция + резюме (если есть)
        prompt.append("<|im_start|>system\n");
        prompt.append("Ты полезный ИИ-ассистент. Давай полные ответы на русском языке.\n");
        if (!conversationSummary.isEmpty()) {
            prompt.append("\nКОНТЕКСТ ПРЕДЫДУЩЕГО ДИАЛОГА (краткое резюме):\n");
            prompt.append(conversationSummary);
        }
        prompt.append("<|im_end|>\n");

        // 2. Только ПОСЛЕДНИЕ RECENT_WINDOW_SIZE сообщений из истории
        int startIndex = Math.max(0, history.size() - RECENT_WINDOW_SIZE);
        for (int i = startIndex; i < history.size(); i++) {
            Message msg = history.get(i);
            String role = msg.isUser() ? "user" : "assistant";
            prompt.append("<|im_start|>").append(role).append("\n")
                    .append(msg.content())
                    .append("<|im_end|>\n");
        }

        // 3. Подсказка, что сейчас очередь ИИ
        prompt.append("<|im_start|>assistant\n");
        return prompt.toString();
    }

    /**
     * Проверяет, нужно ли сжать старую часть истории в резюме.
     * Запускается асинхронно, чтобы не блокировать UI.
     */
    private void checkAndSummarizeIfNeeded() {
        // Срабатывает только если накопилось достаточно сообщений с прошлого раза
        if (messagesSinceLastSummary >= SUMMARIZE_TRIGGER && !isSummarizing) {
            isSummarizing = true;

            // Берём для сжатия всё, кроме последних RECENT_WINDOW_SIZE сообщений
            int safeWindow = Math.min(history.size(), RECENT_WINDOW_SIZE);
            List<Message> toSummarize = new ArrayList<>(history.subList(0, history.size() - safeWindow));

            String summarizePrompt = buildSummarizePrompt(toSummarize);

            new Thread(() -> {
                String summary = llmService.generateSync(summarizePrompt);
                Platform.runLater(() -> {
                    conversationSummary = summary;
                    messagesSinceLastSummary = 0; // СБРАСЫВАЕМ счётчик, чтобы не зациклить
                    isSummarizing = false;
                    log.info("Резюме диалога обновлено");
                });
            }).start();
        }
    }

    /**
     * Строит промпт, который просит модель сжать диалог в короткое резюме.
     */
    private String buildSummarizePrompt(List<Message> oldMessages) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("<|im_start|>system\n");
        prompt.append("Ты — помощник, который сжимает диалог в короткое резюме. ");
        prompt.append("Сохраняй ключевые факты: имя пользователя, его предпочтения, ");
        prompt.append("обсуждаемые темы, важные решения. Пиши кратко, 3-5 предложений, на русском языке.");
        prompt.append("<|im_end|>\n");

        // Если уже есть старое резюме — добавляем его, чтобы модель учла
        if (!conversationSummary.isEmpty()) {
            prompt.append("Предыдущее резюме: ").append(conversationSummary).append("\n\n");
        }

        prompt.append("Новые сообщения диалога:\n");
        for (Message msg : oldMessages) {
            String role = msg.isUser() ? "Пользователь" : "Ассистент";
            prompt.append(role).append(": ").append(msg.content()).append("\n");
        }

        prompt.append("\nОбнови резюме, добавив новую информацию:");
        prompt.append("<|im_start|>assistant\n");
        return prompt.toString();
    }

    public record Message(String content, boolean isUser) {}
}
package my.project.services;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.control.ScrollPane;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import my.project.ui.ChatView;

/**
 * JavaFX-реализация интерфейса ChatView.
 *
 * Отвечает ТОЛЬКО за отображение:
 * - Создание и обновление пузырей сообщений
 * - Управление полем ввода и кнопками
 * - Скролл к последнему сообщению
 *
 * НЕ знает про:
 * - Agent, модель, память, историю
 * - Логику диалога (промпты, суммаризация)
 *
 * Все методы вызываются из UI-потока (JavaFX Application Thread).
 */
@Slf4j
public class ChatController implements ChatView {

    /** Корневой контейнер всего UI чата (BorderPane: центр — скролл, низ — поле ввода) */
    @Getter
    private final BorderPane root;

    /** Контейнер для пузырей сообщений (вертикальный список внутри ScrollPane) */
    private final VBox messagesContainer;

    /** Скролл для контейнера сообщений — автоматически прокручивается вниз при новых сообщениях */
    private final ScrollPane scrollPane;

    /** Поле ввода текста пользователя — блокируется до загрузки модели и во время генерации */
    private final TextField inputField;

    /** Кнопка "Отправить" — отправляет текущий текст из inputField через Listener */
    private final Button sendButton;

    /** Кнопка "Стоп" — отменяет текущую генерацию через Listener.onStopRequested() */
    private final Button stopButton;

    /**
     * Слушатель событий UI. Реализуется ChatPresenter.
     * Регистрируется через setListener() при инициализации Presenter'а.
     */
    private Listener listener;

    /**
     * Ссылка на Label текущего ответа ИИ.
     * Нужна для стриминга: updateAiBubble() обновляет текст именно в этом Label.
     * Обнуляется в completeAiBubble() после завершения генерации.
     */
    private Label currentAiLabel;

    /**
     * Создаёт UI чата.
     * Не загружает модель — это делает Presenter через initializeModel().
     * При создании все элементы управления заблокированы (setDisable(true)).
     */
    public ChatController() {
        // Контейнер для сообщений
        messagesContainer = new VBox(10);
        messagesContainer.setPadding(new Insets(10));
        messagesContainer.setStyle("-fx-background-color: #f4f4f9;");
        messagesContainer.setFillWidth(true);

        // Скролл
        scrollPane = new ScrollPane(messagesContainer);
        scrollPane.setStyle("-fx-background-color: transparent;");
        scrollPane.setFitToWidth(true);
        scrollPane.setVbarPolicy(ScrollPane.ScrollBarPolicy.ALWAYS);
        scrollPane.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);

        // Поле ввода
        inputField = new TextField();
        inputField.setPromptText("Спросите что-нибудь...");
        inputField.setPrefHeight(40);
        inputField.setDisable(true); // Заблокировано до загрузки модели

        // Кнопка "Отправить"
        sendButton = new Button("Отправить");
        sendButton.setPrefWidth(100);
        sendButton.setStyle("-fx-background-color: #10a37f; -fx-text-fill: white;");
        sendButton.setDisable(true); // Заблокировано до загрузки модели

        // Кнопка "Стоп"
        stopButton = new Button("Стоп");
        stopButton.setPrefWidth(80);
        stopButton.setStyle("-fx-background-color: #ff4444; -fx-text-fill: white;");
        stopButton.setDisable(true);

        // Обработчики событий — делегируют Listener'у (Presenter'у)
        stopButton.setOnAction(e -> {
            if (listener != null) listener.onStopRequested();
        });
        sendButton.setOnAction(e -> handleSend());
        inputField.setOnAction(e -> handleSend());

        // Панель ввода (поле + кнопки)
        HBox inputBox = new HBox(10, inputField, sendButton, stopButton);
        inputBox.setPadding(new Insets(10));
        inputBox.setStyle("-fx-background-color: white; -fx-border-color: #ddd; -fx-border-width: 1 0 0 0;");

        // Корневой контейнер
        root = new BorderPane();
        root.setCenter(scrollPane);
        root.setBottom(inputBox);
    }

    /**
     * Обработчик отправки сообщения.
     * Вызывается при клике "Отправить" или нажатии Enter в поле ввода.
     * Передаёт текст Listener'у (Presenter'у) и очищает поле ввода.
     * Игнорирует пустой ввод.
     */
    private void handleSend() {
        String text = inputField.getText().trim();
        if (text.isEmpty()) return;
        if (listener != null) {
            listener.onUserInput(text);
            inputField.clear();
        }
    }

    /**
     * {@inheritDoc}
     * Создаёт новый пузырь пользователя и добавляет его в messagesContainer.
     */
    @Override
    public void showUserMessage(String text) {
        VBox bubble = createMessageBubble(text, true);
        messagesContainer.getChildren().add(bubble);
        scrollToBottom();
    }

    /**
     * {@inheritDoc}
     * Создаёт пустой пузырь ИИ и сохраняет ссылку на его Label в currentAiLabel.
     * Этот Label будет обновляться через updateAiBubble() во время стриминга.
     */
    @Override
    public void prepareAiBubble() {
        VBox bubble = createMessageBubble("", false);
        messagesContainer.getChildren().add(bubble);
        currentAiLabel = (Label) bubble.getChildren().getFirst();
        scrollToBottom();
    }

    /**
     * {@inheritDoc}
     * Обновляет текст в currentAiLabel. Вызывается для каждого токена из Agent.
     */
    @Override
    public void updateAiBubble(String accumulatedText) {
        if (currentAiLabel != null) {
            currentAiLabel.setText(accumulatedText);
            scrollToBottom();
        }
    }

    /**
     * {@inheritDoc}
     * Если ответ пустой — удаляет последний пузырь (пустой ответ не показываем).
     * Обнуляет currentAiLabel.
     */
    @Override
    public void completeAiBubble(String finalResponse) {
        if (finalResponse == null || finalResponse.isEmpty()) {
            if (!messagesContainer.getChildren().isEmpty()) {
                messagesContainer.getChildren().removeLast();
            }
        }
        currentAiLabel = null;
    }

    /**
     * {@inheritDoc}
     * loading=true: блокирует ввод, меняет текст кнопки на "Генерация...", активирует "Стоп".
     * loading=false: разблокирует ввод, возвращает текст кнопки, деактивирует "Стоп".
     */
    @Override
    public void setLoadingState(boolean loading) {
        if (loading) {
            sendButton.setDisable(true);
            sendButton.setText("Генерация...");
            stopButton.setDisable(false);
        } else {
            sendButton.setDisable(false);
            sendButton.setText("Отправить");
            stopButton.setDisable(true);
            inputField.setDisable(false);
            inputField.requestFocus();
        }
    }

    /**
     * {@inheritDoc}
     * Показывает модальное окно с ошибкой (Alert.AlertType.ERROR).
     */
    @Override
    public void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * {@inheritDoc}
     * Presenter вызывает этот метод при создании, чтобы получать события UI.
     */
    @Override
    public void setListener(Listener listener) {
        this.listener = listener;
    }

    /**
     * Создаёт визуальный пузырь сообщения.
     *
     * @param text   текст сообщения
     * @param isUser true — синий пузырь справа (пользователь),
     *               false — серый пузырь слева (ИИ)
     * @return VBox с Label внутри, готовый для добавления в messagesContainer
     */
    private VBox createMessageBubble(String text, boolean isUser) {
        VBox bubble = new VBox();
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMaxWidth(Double.MAX_VALUE);
        label.setStyle("-fx-font-size: 14px;");
        bubble.getChildren().add(label);
        bubble.setPadding(new Insets(10, 15, 10, 15));
        bubble.setMaxWidth(700);
        bubble.setStyle(isUser
                ? "-fx-background-color: #0084ff; -fx-background-radius: 18; -fx-alignment: center-right;"
                : "-fx-background-color: #f0f0f0; -fx-background-radius: 18; -fx-alignment: center-left;"
        );
        if (isUser) {
            label.setStyle("-fx-text-fill: white; -fx-font-size: 14px;");
        } else {
            label.setStyle("-fx-text-fill: #333; -fx-font-size: 14px;");
        }
        VBox.setMargin(bubble, isUser
                ? new Insets(0, 0, 10, 100)
                : new Insets(0, 100, 10, 0)
        );
        return bubble;
    }

    /**
     * Прокручивает scrollPane к последнему сообщению.
     * Выполняется через Platform.runLater, чтобы сработало после обновления layout.
     */
    private void scrollToBottom() {
        Platform.runLater(() -> scrollPane.setVvalue(1.0));
    }
}
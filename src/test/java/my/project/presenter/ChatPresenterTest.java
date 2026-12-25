package my.project.presenter;

import my.project.agent.Agent;
import my.project.agent.AgentCallback;
import my.project.model.LlmClient;
import my.project.ui.ChatView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatPresenterTest {

    @Mock
    private ChatView mockView;

    @Mock
    private Agent mockAgent;

    @Mock
    private LlmClient mockLlmClient;

    private ChatPresenter presenter;

    /**
     * Перехватываем Listener, который Presenter регистрирует в View.
     * Чтобы тесты могли эмулировать события UI.
     */
    private ChatView.Listener capturedListener;

    @BeforeEach
    void setUp() {
        // Подменяем uiExecutor на синхронный вызов — тесты не требуют JavaFX
        presenter = new ChatPresenter(mockView, mockAgent, mockLlmClient, Runnable::run);

        // Захватываем Listener, который Presenter зарегистрировал в View
        ArgumentCaptor<ChatView.Listener> listenerCaptor = ArgumentCaptor.forClass(ChatView.Listener.class);
        verify(mockView).setListener(listenerCaptor.capture());
        capturedListener = listenerCaptor.getValue();
    }

    @Test
    void constructor_shouldRegisterListenerInView() {
        // Listener уже проверен в setUp через verify
        assertNotNull(capturedListener);
    }

    @Test
    void onUserInput_shouldShowMessageAndPrepareBubble() {
        capturedListener.onUserInput("Привет");

        verify(mockView).showUserMessage("Привет");
        verify(mockView).prepareAiBubble();
        verify(mockView).setLoadingState(true);
    }

    @Test
    void onUserInput_shouldDelegateToAgent() {
        capturedListener.onUserInput("Вопрос");

        ArgumentCaptor<String> inputCaptor = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<AgentCallback> callbackCaptor = ArgumentCaptor.forClass(AgentCallback.class);

        verify(mockAgent).processInput(inputCaptor.capture(), callbackCaptor.capture());

        assertEquals("Вопрос", inputCaptor.getValue());
        assertNotNull(callbackCaptor.getValue());
    }

    @Test
    void onStopRequested_shouldCallAgentCancel() {
        capturedListener.onStopRequested();
        verify(mockAgent).cancel();
    }

    @Test
    void agentCallback_onToken_shouldUpdateBubble() {
        // Настраиваем мок: при вызове processInput сразу вызываем callback.onToken
        doAnswer(invocation -> {
            AgentCallback callback = invocation.getArgument(1);
            callback.onToken("При");
            callback.onToken("Привет");
            return null;
        }).when(mockAgent).processInput(anyString(), any());

        capturedListener.onUserInput("Скажи привет");

        // Проверяем, что view.updateAiBubble был вызван с накапливающимся текстом
        verify(mockView).updateAiBubble("При");
        verify(mockView).updateAiBubble("Привет");
    }

    @Test
    void agentCallback_onComplete_shouldCompleteBubbleAndResetLoading() {
        // Настраиваем мок: при вызове processInput сразу вызываем callback.onComplete
        doAnswer(invocation -> {
            AgentCallback callback = invocation.getArgument(1);
            callback.onComplete("Ответ модели");
            return null;
        }).when(mockAgent).processInput(anyString(), any());

        capturedListener.onUserInput("Вопрос");

        verify(mockView).completeAiBubble("Ответ модели");
        verify(mockView).setLoadingState(false);
    }

    @Test
    void agentCallback_onError_shouldShowErrorAndResetLoading() {
        // Настраиваем мок: при вызове processInput сразу вызываем callback.onError
        doAnswer(invocation -> {
            AgentCallback callback = invocation.getArgument(1);
            callback.onError("Ошибка генерации");
            return null;
        }).when(mockAgent).processInput(anyString(), any());

        capturedListener.onUserInput("Вопрос");

        verify(mockView).showError("Ошибка генерации");
        verify(mockView).setLoadingState(false);
    }

    @Test
    void agentCallback_onCancelled_shouldCompleteEmptyBubbleAndResetLoading() {
        // Настраиваем мок: при вызове processInput сразу вызываем callback.onCancelled
        doAnswer(invocation -> {
            AgentCallback callback = invocation.getArgument(1);
            callback.onCancelled();
            return null;
        }).when(mockAgent).processInput(anyString(), any());

        capturedListener.onUserInput("Вопрос");

        // Пустой ответ → view.completeAiBubble("")
        verify(mockView).completeAiBubble("");
        verify(mockView).setLoadingState(false);
        // onError НЕ должен вызываться
        verify(mockView, never()).showError(anyString());
    }

    @Test
    void initializeModel_shouldCallLlmClientInitialize() throws InterruptedException {
        // Запускаем инициализацию
        presenter.initializeModel();

        // Даём время на фоновый поток
        Thread.sleep(100);

        verify(mockLlmClient).initialize();
        verify(mockView).setLoadingState(false);
    }

    @Test
    void initializeModel_shouldShowErrorOnFailure() throws InterruptedException {
        // Настраиваем мок: initialize бросает исключение
        doThrow(new RuntimeException("Модель не найдена"))
                .when(mockLlmClient).initialize();

        presenter.initializeModel();

        // Даём время на фоновый поток
        Thread.sleep(100);

        verify(mockView).showError(contains("Модель не найдена"));
    }

    @Test
    void shutdown_shouldCallLlmClientClose() {
        presenter.shutdown();
        verify(mockLlmClient).close();
    }
}
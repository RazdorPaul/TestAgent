package my.project.services;

import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.*;

@ExtendWith(MockitoExtension.class)
class ChatControllerTest {

    @Mock
    private LlmService mockLlmService;

    private ChatController controller;

    @BeforeAll
    static void initJavaFXToolkit() throws Exception {
        // System properties должны быть выставлены ДО первого обращения к JavaFX
        System.setProperty("glass.platform", "Monocle");
        System.setProperty("monocle.platform", "Headless");
        System.setProperty("prism.order", "sw");
        System.setProperty("prism.text", "t2k");
        System.setProperty("java.awt.headless", "true");

        // Инициализируем toolkit и ждём завершения
        CountDownLatch latch = new CountDownLatch(1);
        Platform.startup(latch::countDown);
        latch.await();
    }

    @BeforeEach
    void setUp() throws Exception {
        // Каждый тест создаём контроллер в JavaFX-потоке
        CountDownLatch latch = new CountDownLatch(1);
        Platform.runLater(() -> {
            controller = new ChatController(mockLlmService);
            latch.countDown();
        });
        latch.await();
    }

    @Test
    void constructor_shouldCreateController() {
        assertNotNull(controller);
        assertNotNull(controller.getRoot());
    }

    @Test
    void getLlmService_shouldReturnMock() {
        assertEquals(mockLlmService, controller.getLlmService());
    }

    @Test
    void messageRecord_shouldStoreData() {
        ChatController.Message msg = new ChatController.Message("test", true);
        assertEquals("test", msg.content());
        assertTrue(msg.isUser());
    }
}
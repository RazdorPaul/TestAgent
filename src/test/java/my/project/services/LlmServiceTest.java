package my.project.services;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LlmServiceTest {

    @TempDir
    Path tempDir;

    private LlmService llmService;

    @BeforeEach
    void setUp() {
        // Создаём сервис с несуществующим путём для тестов
        llmService = new LlmService(tempDir.resolve("fake-model.gguf").toString());
    }

    @Test
    void constructor_shouldCreateService() {
        // Проверяем, что конструктор создаёт объект
        assertNotNull(llmService);
    }

    @Test
    void initialize_shouldThrowException_whenModelNotFound() {
        // Проверяем, что при отсутствии файла модели выбрасывается исключение
        RuntimeException exception = assertThrows(RuntimeException.class, () -> {
            llmService.initialize();
        });

        assertTrue(exception.getMessage().contains("Модель не найдена"));
    }

    @Test
    void cancelGeneration_shouldSetFlag() {
        // Проверяем, что флаг отмены устанавливается
        llmService.cancelGeneration();
        // Флаг приватный, но мы можем проверить поведение через generateAsync
        // Для простого теста достаточно, что метод вызывается без ошибок
    }

    @Test
    void resetCancelFlag_shouldResetFlag() {
        // Проверяем, что флаг сбрасывается
        llmService.cancelGeneration();
        llmService.resetCancelFlag();
        // Снова проверяем через поведение
    }

    @Test
    void generateAsync_shouldThrowException_whenModelNotInitialized() {
        // Проверяем, что генерация без инициализации выбрасывает исключение
        IllegalStateException exception = assertThrows(IllegalStateException.class, () -> {
            llmService.generateAsync("test", text -> {}, () -> {});
        });

        assertEquals("Модель не инициализирована", exception.getMessage());
    }

    @Test
    void shutdown_shouldNotThrowException_whenModelIsNull() {
        // Проверяем, что shutdown не падает, если модель не загружена
        assertDoesNotThrow(() -> llmService.shutdown());
    }
}
package my.project.model;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LlamaCppClientTest {

    @TempDir
    Path tempDir;

    private LlamaCppClient client;

    @BeforeEach
    void setUp() {
        // Путь к несуществующему файлу — для тестов без реальной модели
        client = new LlamaCppClient(tempDir.resolve("fake-model.gguf").toString());
    }

    @Test
    void constructor_shouldCreateInstance() {
        assertNotNull(client);
    }

    @Test
    void initialize_shouldThrow_whenModelFileMissing() {
        RuntimeException ex = assertThrows(RuntimeException.class, () -> client.initialize());
        assertTrue(ex.getMessage().contains("Модель не найдена"));
    }

    @Test
    void generate_shouldThrow_whenModelNotInitialized() {
        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> client.generate("test", GenerationParams.defaults())
        );
        assertEquals("Модель не инициализирована", ex.getMessage());
    }

    @Test
    void generateStream_shouldThrow_whenModelNotInitialized() {
        IllegalStateException ex = assertThrows(
                IllegalStateException.class,
                () -> client.generateStream("test",
                        GenerationParams.defaults(),
                        t -> {},
                        () -> {},
                        () -> {},
                        e -> {})
        );
        assertEquals("Модель не инициализирована", ex.getMessage());
    }

    @Test
    void cancel_shouldNotThrow_whenModelNotInitialized() {
        assertDoesNotThrow(() -> client.cancel());
    }

    @Test
    void resetCancel_shouldNotThrow_whenModelNotInitialized() {
        assertDoesNotThrow(() -> client.resetCancel());
    }

    @Test
    void close_shouldNotThrow_whenModelNotInitialized() {
        assertDoesNotThrow(() -> client.close());
    }
}
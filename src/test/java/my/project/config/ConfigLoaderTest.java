package my.project.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class ConfigLoaderTest {

    @TempDir
    Path tempDir;

    private ConfigLoader loader;

    @BeforeEach
    void setUp() {
        loader = new ConfigLoader(tempDir);
    }

    @Test
    void load_shouldReturnDefaults_whenFileNotExists() {
        AppConfig config = loader.load();
        assertNotNull(config);
        assertEquals("models/model.gguf", config.modelPath());
    }

    @Test
    void save_and_load_shouldPersistConfig() {
        AppConfig original = AppConfig.defaults().withModelPath("/custom/model.gguf");
        loader.save(original);

        AppConfig loaded = loader.load();
        assertEquals("/custom/model.gguf", loaded.modelPath());
    }
}
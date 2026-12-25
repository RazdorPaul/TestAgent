package my.project.config;

import org.junit.jupiter.api.Test;

import my.project.model.GenerationParams;

import static org.junit.jupiter.api.Assertions.*;

class AppConfigTest {

    @Test
    void defaults_shouldReturnValidConfig() {
        AppConfig config = AppConfig.defaults();

        assertEquals("models/model.gguf", config.modelPath());
        assertNotNull(config.generationParams());
        assertEquals(15, config.recentWindowSize());
        assertEquals(20, config.summarizeTrigger());
        assertTrue(config.systemPrompt().contains("ИИ-ассистент"));
    }

    @Test
    void defaults_generationParamsShouldNotBeNull() {
        assertNotNull(AppConfig.defaults().generationParams());
    }

    @Test
    void withModelPath_shouldReturnNewInstanceWithChangedValue() {
        AppConfig original = AppConfig.defaults();
        AppConfig modified = original.withModelPath("/custom/model.gguf");

        assertNotSame(original, modified);
        assertEquals("models/model.gguf", original.modelPath());
        assertEquals("/custom/model.gguf", modified.modelPath());
        assertEquals(original.generationParams(), modified.generationParams());
    }

    @Test
    void withGenerationParams_shouldReturnNewInstanceWithChangedValue() {
        AppConfig original = AppConfig.defaults();
        GenerationParams newParams = GenerationParams.defaults().withTemperature(0.5f);
        AppConfig modified = original.withGenerationParams(newParams);

        assertNotSame(original, modified);
        assertEquals(0.7f, original.generationParams().temperature());
        assertEquals(0.5f, modified.generationParams().temperature());
    }

    @Test
    void withRecentWindowSize_shouldReturnNewInstanceWithChangedValue() {
        AppConfig original = AppConfig.defaults();
        AppConfig modified = original.withRecentWindowSize(20);

        assertNotSame(original, modified);
        assertEquals(15, original.recentWindowSize());
        assertEquals(20, modified.recentWindowSize());
    }

    @Test
    void withSummarizeTrigger_shouldReturnNewInstanceWithChangedValue() {
        AppConfig original = AppConfig.defaults();
        AppConfig modified = original.withSummarizeTrigger(30);

        assertNotSame(original, modified);
        assertEquals(20, original.summarizeTrigger());
        assertEquals(30, modified.summarizeTrigger());
    }

    @Test
    void withSystemPrompt_shouldReturnNewInstanceWithChangedValue() {
        AppConfig original = AppConfig.defaults();
        AppConfig modified = original.withSystemPrompt("Новый промпт");

        assertNotSame(original, modified);
        assertTrue(original.systemPrompt().contains("ИИ-ассистент"));
        assertEquals("Новый промпт", modified.systemPrompt());
    }
}
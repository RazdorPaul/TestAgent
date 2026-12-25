package my.project.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GenerationParamsTest {

    @Test
    void defaults_shouldReturnReasonableValues() {
        GenerationParams params = GenerationParams.defaults();

        assertEquals(0.7f, params.temperature());
        assertEquals(0.9f, params.topP());
        assertEquals(35, params.topK());
        assertEquals(1.1f, params.repeatPenalty());
        assertEquals(4096, params.maxTokens());
        assertEquals(99, params.gpuLayers());
        assertTrue(params.cachePrompt());
    }

    @Test
    void forSummarization_shouldUseLowTemperatureAndShortOutput() {
        GenerationParams params = GenerationParams.forSummarization();

        assertEquals(0.3f, params.temperature());
        assertEquals(512, params.maxTokens());
    }

    @Test
    void defaults_and_forSummarization_shouldDiffer() {
        assertNotEquals(GenerationParams.defaults().temperature(),
                GenerationParams.forSummarization().temperature());
        assertNotEquals(GenerationParams.defaults().maxTokens(),
                GenerationParams.forSummarization().maxTokens());
    }

    @Test
    void withTemperature_shouldReturnNewInstanceWithChangedValue() {
        GenerationParams original = GenerationParams.defaults();
        GenerationParams modified = original.withTemperature(0.9f);

        assertNotSame(original, modified);
        assertEquals(0.7f, original.temperature());
        assertEquals(0.9f, modified.temperature());
        assertEquals(original.topP(), modified.topP());
    }

    @Test
    void withTopP_shouldReturnNewInstanceWithChangedValue() {
        GenerationParams original = GenerationParams.defaults();
        GenerationParams modified = original.withTopP(0.95f);

        assertNotSame(original, modified);
        assertEquals(0.9f, original.topP());
        assertEquals(0.95f, modified.topP());
    }

    @Test
    void withTopK_shouldReturnNewInstanceWithChangedValue() {
        GenerationParams original = GenerationParams.defaults();
        GenerationParams modified = original.withTopK(50);

        assertNotSame(original, modified);
        assertEquals(35, original.topK());
        assertEquals(50, modified.topK());
    }

    @Test
    void withRepeatPenalty_shouldReturnNewInstanceWithChangedValue() {
        GenerationParams original = GenerationParams.defaults();
        GenerationParams modified = original.withRepeatPenalty(1.2f);

        assertNotSame(original, modified);
        assertEquals(1.1f, original.repeatPenalty());
        assertEquals(1.2f, modified.repeatPenalty());
    }

    @Test
    void withMaxTokens_shouldReturnNewInstanceWithChangedValue() {
        GenerationParams original = GenerationParams.defaults();
        GenerationParams modified = original.withMaxTokens(2048);

        assertNotSame(original, modified);
        assertEquals(4096, original.maxTokens());
        assertEquals(2048, modified.maxTokens());
    }

    @Test
    void withGpuLayers_shouldReturnNewInstanceWithChangedValue() {
        GenerationParams original = GenerationParams.defaults();
        GenerationParams modified = original.withGpuLayers(20);

        assertNotSame(original, modified);
        assertEquals(99, original.gpuLayers());
        assertEquals(20, modified.gpuLayers());
    }

    @Test
    void withCachePrompt_shouldReturnNewInstanceWithChangedValue() {
        GenerationParams original = GenerationParams.defaults();
        GenerationParams modified = original.withCachePrompt(false);

        assertNotSame(original, modified);
        assertTrue(original.cachePrompt());
        assertFalse(modified.cachePrompt());
    }

    @Test
    void chainingMultipleWithMethods_shouldWork() {
        GenerationParams params = GenerationParams.defaults()
                .withTemperature(0.5f)
                .withMaxTokens(1024)
                .withGpuLayers(30);

        assertEquals(0.5f, params.temperature());
        assertEquals(1024, params.maxTokens());
        assertEquals(30, params.gpuLayers());
    }
}
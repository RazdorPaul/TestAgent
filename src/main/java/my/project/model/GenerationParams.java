package my.project.model;

/**
 * Параметры генерации ответа моделью.
 * Все поля неизменяемые — record.
 */
public record GenerationParams(
        float temperature,
        float topP,
        int topK,
        float repeatPenalty,
        int maxTokens,
        int gpuLayers,
        boolean cachePrompt
) {
    /**
     * Дефолтные параметры — разумные значения по умолчанию.
     */
    public static GenerationParams defaults() {
        return new GenerationParams(
                0.7f,   // temperature
                0.9f,   // topP
                35,     // topK
                1.1f,   // repeatPenalty
                4096,   // maxTokens
                99,     // gpuLayers (99 = "максимум, сколько влезет в VRAM")
                true    // cachePrompt
        );
    }

    /**
     * Параметры для служебных задач (суммаризация и т.п.) — низкая температура.
     */
    public static GenerationParams forSummarization() {
        return new GenerationParams(
                0.3f,   // temperature — ниже для более точного резюме
                0.9f,
                35,
                1.1f,
                512,    // maxTokens — резюме короткое
                99,
                true
        );
    }

    public GenerationParams withTemperature(float temperature) {
        return new GenerationParams(temperature, topP, topK, repeatPenalty, maxTokens, gpuLayers, cachePrompt);
    }

    public GenerationParams withTopP(float topP) {
        return new GenerationParams(temperature, topP, topK, repeatPenalty, maxTokens, gpuLayers, cachePrompt);
    }

    public GenerationParams withTopK(int topK) {
        return new GenerationParams(temperature, topP, topK, repeatPenalty, maxTokens, gpuLayers, cachePrompt);
    }

    public GenerationParams withRepeatPenalty(float repeatPenalty) {
        return new GenerationParams(temperature, topP, topK, repeatPenalty, maxTokens, gpuLayers, cachePrompt);
    }

    public GenerationParams withMaxTokens(int maxTokens) {
        return new GenerationParams(temperature, topP, topK, repeatPenalty, maxTokens, gpuLayers, cachePrompt);
    }

    public GenerationParams withGpuLayers(int gpuLayers) {
        return new GenerationParams(temperature, topP, topK, repeatPenalty, maxTokens, gpuLayers, cachePrompt);
    }

    public GenerationParams withCachePrompt(boolean cachePrompt) {
        return new GenerationParams(temperature, topP, topK, repeatPenalty, maxTokens, gpuLayers, cachePrompt);
    }
}
package my.project.config;

import my.project.model.GenerationParams;

/**
 * Глобальная конфигурация приложения.
 * Загружается из config.json, может меняться через UI.
 */
public record AppConfig(
        String modelPath,
        GenerationParams generationParams,
        int recentWindowSize,
        int summarizeTrigger,
        String systemPrompt
) {
    /**
     * Дефолтная конфигурация — то, что было захардкожено раньше.
     */
    public static AppConfig defaults() {
        return new AppConfig(
                "models/model.gguf",
                GenerationParams.defaults(),
                15,     // recentWindowSize
                20,     // summarizeTrigger
                "Ты полезный ИИ-ассистент. Давай полные ответы на русском языке."
        );
    }

    // With-методы для удобного изменения отдельных параметров
    public AppConfig withModelPath(String modelPath) {
        return new AppConfig(modelPath, generationParams, recentWindowSize, summarizeTrigger, systemPrompt);
    }

    public AppConfig withGenerationParams(GenerationParams generationParams) {
        return new AppConfig(modelPath, generationParams, recentWindowSize, summarizeTrigger, systemPrompt);
    }

    public AppConfig withRecentWindowSize(int recentWindowSize) {
        return new AppConfig(modelPath, generationParams, recentWindowSize, summarizeTrigger, systemPrompt);
    }

    public AppConfig withSummarizeTrigger(int summarizeTrigger) {
        return new AppConfig(modelPath, generationParams, recentWindowSize, summarizeTrigger, systemPrompt);
    }

    public AppConfig withSystemPrompt(String systemPrompt) {
        return new AppConfig(modelPath, generationParams, recentWindowSize, summarizeTrigger, systemPrompt);
    }
}
package my.project.services;

import de.kherud.llama.InferenceParameters;
import de.kherud.llama.LlamaModel;
import de.kherud.llama.LlamaOutput;
import de.kherud.llama.ModelParameters;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.util.function.Consumer;

@Slf4j
public class LlmService {

    private LlamaModel model;
    private final String modelPath;
    private volatile boolean isCancelled = false; // Флаг для остановки генерации

    public LlmService(String modelPath) {
        this.modelPath = modelPath;
    }

    public void initialize() {
        File modelFile = new File(modelPath);
        if (!modelFile.exists()) {
            throw new RuntimeException("Модель не найдена: " + modelPath);
        }

        log.info("Загрузка модели из: {}", modelPath);
        ModelParameters modelParams = new ModelParameters()
                .setModel(modelPath)
                .setGpuLayers(0);

        this.model = new LlamaModel(modelParams);
        log.info("Модель успешно загружена.");
    }

    public void generateAsync(String prompt, Consumer<String> onTokenUpdate, Runnable onComplete) {
        if (model == null) {
            throw new IllegalStateException("Модель не инициализирована");
        }
        new Thread(() -> {
            try {
                InferenceParameters infParams = new InferenceParameters(prompt)
                        .setTemperature(0.7f)
                        .setRepeatPenalty(1.1f)
                        .setNPredict(4096)
                        .setTopP(0.9f)
                        .setTopK(35)
                        .setCachePrompt(true);
                StringBuilder fullResponse = new StringBuilder();
                for (LlamaOutput output : model.generate(infParams)) {
                    if (isCancelled) {
                        log.info("Генерация отменена пользователем.");
                        break;
                    }
                    fullResponse.append(output.text);
                    onTokenUpdate.accept(fullResponse.toString());
                }
            } catch (Exception e) {
                log.error("Ошибка генерации", e);
                onTokenUpdate.accept("Ошибка генерации: " + e.getMessage());
            } finally {
                onComplete.run();
            }
        }).start();
    }

    public void cancelGeneration() {
        this.isCancelled = true;
    }

    public void resetCancelFlag() {
        this.isCancelled = false;
    }

    public void shutdown() {
        if (model != null) {
            model.close();
        }
    }

    /**
     * Синхронная генерация — возвращает полный текст.
     * Используется для служебных задач (суммаризация и т.п.).
     */
    public String generateSync(String prompt) {
        if (model == null) {
            throw new IllegalStateException("Модель не инициализирована");
        }
        InferenceParameters infParams = new InferenceParameters(prompt)
                .setTemperature(0.3f)
                .setNPredict(512)
                .setTopP(0.9f);
        StringBuilder result = new StringBuilder();
        for (LlamaOutput output : model.generate(infParams)) {
            if (isCancelled) break;
            result.append(output.text);
        }
        return result.toString().trim();
    }
}
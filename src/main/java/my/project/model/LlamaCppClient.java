package my.project.model;

import de.kherud.llama.InferenceParameters;
import de.kherud.llama.LlamaModel;
import de.kherud.llama.LlamaOutput;
import de.kherud.llama.ModelParameters;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.util.function.Consumer;

@Slf4j
public class LlamaCppClient implements LlmClient {

    private LlamaModel model;
    private final String modelPath;
    private volatile boolean isCancelled = false;

    public LlamaCppClient(String modelPath) {
        this.modelPath = modelPath;
    }

    @Override
    public void initialize() {
        File modelFile = new File(modelPath);
        if (!modelFile.exists()) {
            throw new RuntimeException("Модель не найдена: " + modelPath);
        }
        log.info("Загрузка модели из: {}", modelPath);
        ModelParameters modelParams = new ModelParameters()
                .setModel(modelPath)
                .setGpuLayers(99); // 99 = максимум, сколько влезет в VRAM
        this.model = new LlamaModel(modelParams);
        log.info("Модель успешно загружена.");
    }

    @Override
    public String generate(String prompt, GenerationParams params) {
        if (model == null) {
            throw new IllegalStateException("Модель не инициализирована");
        }
        InferenceParameters infParams = new InferenceParameters(prompt)
                .setTemperature(params.temperature())
                .setRepeatPenalty(params.repeatPenalty())
                .setNPredict(params.maxTokens())
                .setTopP(params.topP())
                .setTopK(params.topK())
                .setCachePrompt(params.cachePrompt());
        StringBuilder result = new StringBuilder();
        for (LlamaOutput output : model.generate(infParams)) {
            if (isCancelled) break;
            result.append(output.text);
        }
        return result.toString().trim();
    }

    @Override
    public void generateStream(String prompt,
                               GenerationParams params,
                               Consumer<String> onToken,
                               Runnable onComplete) {
        if (model == null) {
            throw new IllegalStateException("Модель не инициализирована");
        }
        new Thread(() -> {
            try {
                InferenceParameters infParams = new InferenceParameters(prompt)
                        .setTemperature(params.temperature())
                        .setRepeatPenalty(params.repeatPenalty())
                        .setNPredict(params.maxTokens())
                        .setTopP(params.topP())
                        .setTopK(params.topK())
                        .setCachePrompt(params.cachePrompt());

                StringBuilder fullResponse = new StringBuilder();
                for (LlamaOutput output : model.generate(infParams)) {
                    if (isCancelled) {
                        log.info("Генерация отменена пользователем.");
                        break;
                    }
                    fullResponse.append(output.text);
                    onToken.accept(fullResponse.toString());
                }
            } catch (Exception e) {
                log.error("Ошибка генерации", e);
                onToken.accept("Ошибка генерации: " + e.getMessage());
            } finally {
                onComplete.run();
            }
        }).start();
    }

    @Override
    public void cancel() {
        this.isCancelled = true;
    }

    @Override
    public void resetCancel() {
        this.isCancelled = false;
    }

    @Override
    public void close() {
        if (model != null) {
            model.close();
        }
    }
}

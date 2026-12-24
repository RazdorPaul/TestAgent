package my.project.services;

import de.kherud.llama.InferenceParameters;
import de.kherud.llama.LlamaModel;
import de.kherud.llama.LlamaOutput;
import de.kherud.llama.ModelParameters;

import java.io.File;
import java.util.function.Consumer;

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

        System.out.println("Загрузка модели...");
        ModelParameters modelParams = new ModelParameters()
                .setModel(modelPath)
                .setGpuLayers(0);

        this.model = new LlamaModel(modelParams);
        System.out.println("Модель готова.");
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
                        System.out.println("Генерация отменена пользователем.");
                        break; // Прерываем цикл, если нажали "Стоп"
                    }
                    String token = output.text;
                    fullResponse.append(token);
                    // Отправляем обновление в UI
                    onTokenUpdate.accept(fullResponse.toString());
                }

            } catch (Exception e) {
                System.err.println("=== ОШИБКА ГЕНЕРАЦИИ ===");
                e.printStackTrace();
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
}
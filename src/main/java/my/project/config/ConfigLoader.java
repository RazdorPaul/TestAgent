package my.project.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Slf4j
public class ConfigLoader {

    private final Path configPath;
    private final ObjectMapper mapper;

    public ConfigLoader(Path baseDir) {
        this.configPath = baseDir.resolve("config.json");
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .enable(SerializationFeature.INDENT_OUTPUT);
    }

    public AppConfig load() {
        if (!Files.exists(configPath)) {
            log.info("Конфиг не найден, используем дефолтный: {}", configPath);
            return AppConfig.defaults();
        }
        try {
            return mapper.readValue(configPath.toFile(), AppConfig.class);
        } catch (IOException e) {
            log.error("Ошибка загрузки конфига, используем дефолтный", e);
            return AppConfig.defaults();
        }
    }

    public void save(AppConfig config) {
        try {
            Files.createDirectories(configPath.getParent());
            mapper.writeValue(configPath.toFile(), config);
            log.info("Конфиг сохранён: {}", configPath);
        } catch (IOException e) {
            log.error("Ошибка сохранения конфига", e);
        }
    }
}
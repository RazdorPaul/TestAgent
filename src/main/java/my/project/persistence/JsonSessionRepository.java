package my.project.persistence;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Slf4j
public class JsonSessionRepository implements SessionRepository {

    private final Path sessionsDir;
    private final ObjectMapper mapper;

    public JsonSessionRepository(Path baseDir) {
        this.sessionsDir = baseDir.resolve("sessions");
        this.mapper = new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .enable(SerializationFeature.INDENT_OUTPUT);
        try {
            Files.createDirectories(sessionsDir);
        } catch (IOException e) {
            log.error("Не удалось создать директорию сессий: {}", sessionsDir, e);
        }
    }

    @Override
    public Session save(Session session) {
        Path file = sessionsDir.resolve(session.id() + ".json");
        try {
            mapper.writeValue(file.toFile(), session);
            log.info("Сессия сохранена: {}", file);
            return session;
        } catch (IOException e) {
            log.error("Ошибка сохранения сессии: {}", session.id(), e);
            throw new RuntimeException("Не удалось сохранить сессию", e);
        }
    }

    @Override
    public Optional<Session> findById(String id) {
        Path file = sessionsDir.resolve(id + ".json");
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        try {
            return Optional.of(mapper.readValue(file.toFile(), Session.class));
        } catch (IOException e) {
            log.error("Ошибка загрузки сессии: {}", id, e);
            return Optional.empty();
        }
    }

    @Override
    public List<SessionMetadata> listAll() {
        List<SessionMetadata> result = new ArrayList<>();
        if (!Files.exists(sessionsDir)) {
            return result;
        }
        try (Stream<Path> files = Files.list(sessionsDir)) {
            files.filter(p -> p.toString().endsWith(".json"))
                    .forEach(p -> {
                        try {
                            Session session = mapper.readValue(p.toFile(), Session.class);
                            result.add(new SessionMetadata(
                                    session.id(),
                                    session.title(),
                                    session.createdAt(),
                                    session.updatedAt()
                            ));
                        } catch (IOException e) {
                            log.error("Ошибка чтения метаданных сессии: {}", p, e);
                        }
                    });
        } catch (IOException e) {
            log.error("Ошибка списка сессий", e);
        }
        return result;
    }

    @Override
    public void delete(String id) {
        Path file = sessionsDir.resolve(id + ".json");
        try {
            Files.deleteIfExists(file);
            log.info("Сессия удалена: {}", id);
        } catch (IOException e) {
            log.error("Ошибка удаления сессии: {}", id, e);
        }
    }
}
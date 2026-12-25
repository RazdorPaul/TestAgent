package my.project.persistence;

import my.project.memory.Message;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class JsonSessionRepositoryTest {

    @TempDir
    Path tempDir;

    private JsonSessionRepository repository;

    @BeforeEach
    void setUp() {
        repository = new JsonSessionRepository(tempDir);
    }

    @Test
    void save_shouldCreateFile() {
        Session session = new Session(
                "test-1",
                "Тестовая сессия",
                LocalDateTime.now(),
                LocalDateTime.now(),
                List.of(new Message("Привет", true)),
                ""
        );

        repository.save(session);

        Optional<Session> loaded = repository.findById("test-1");
        assertTrue(loaded.isPresent());
        assertEquals("Тестовая сессия", loaded.get().title());
    }

    @Test
    void findById_shouldReturnEmpty_whenNotFound() {
        Optional<Session> result = repository.findById("nonexistent");
        assertTrue(result.isEmpty());
    }

    @Test
    void listAll_shouldReturnAllSessions() {
        repository.save(new Session("s1", "Сессия 1", LocalDateTime.now(), LocalDateTime.now(), List.of(), ""));
        repository.save(new Session("s2", "Сессия 2", LocalDateTime.now(), LocalDateTime.now(), List.of(), ""));

        List<SessionMetadata> all = repository.listAll();
        assertEquals(2, all.size());
    }

    @Test
    void delete_shouldRemoveSession() {
        repository.save(new Session("to-delete", "Удалить", LocalDateTime.now(), LocalDateTime.now(), List.of(), ""));
        repository.delete("to-delete");

        Optional<Session> result = repository.findById("to-delete");
        assertTrue(result.isEmpty());
    }
}
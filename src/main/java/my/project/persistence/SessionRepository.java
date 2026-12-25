package my.project.persistence;

import java.util.List;
import java.util.Optional;

/**
 * Репозиторий сессий — абстракция над хранилищем.
 * Реализации: JsonSessionRepository (файлы), SqlSessionRepository (БД) и т.д.
 */
public interface SessionRepository {

    /**
     * Сохранить или обновить сессию.
     */
    Session save(Session session);

    /**
     * Найти сессию по ID.
     */
    Optional<Session> findById(String id);

    /**
     * Список всех сессий (только метаданные, без загрузки сообщений).
     */
    List<SessionMetadata> listAll();

    /**
     * Удалить сессию по ID.
     */
    void delete(String id);
}
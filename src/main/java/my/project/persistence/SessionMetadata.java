package my.project.persistence;

import java.time.LocalDateTime;

/**
 * Краткие метаданные сессии — для отображения в списке без загрузки всех сообщений.
 */
public record SessionMetadata(
        String id,
        String title,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {}
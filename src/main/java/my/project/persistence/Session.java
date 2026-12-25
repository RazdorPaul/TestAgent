package my.project.persistence;

import my.project.memory.Message;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Модель сессии диалога — то, что сохраняется на диск.
 */
public record Session(
        String id,
        String title,
        LocalDateTime createdAt,
        LocalDateTime updatedAt,
        List<Message> messages,
        String summary
) {}
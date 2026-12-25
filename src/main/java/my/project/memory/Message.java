package my.project.memory;

/**
 * Запись одного сообщения в диалоге.
 */
public record Message(String content, boolean isUser) {}
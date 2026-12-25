package my.project.tools;

/**
 * Абстракция инструмента, который агент может использовать.
 * Примеры: CalculatorTool, WebSearchTool, CodeExecutorTool.
 */
public interface Tool {

    /**
     * Имя инструмента (используется моделью для выбора).
     */
    String getName();

    /**
     * Описание для модели — что умеет инструмент.
     */
    String getDescription();

    /**
     * JSON-схема параметров, которые принимает инструмент.
     */
    String getParametersSchema();

    /**
     * Выполнить инструмент с переданными аргументами.
     *
     * @param arguments JSON-строка с аргументами
     * @return результат выполнения
     */
    String execute(String arguments);
}
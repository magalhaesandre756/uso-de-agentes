package br.edu.taskmanager.exception;

/** Regra de negócio violada em um campo da tarefa. Vira HTTP 400 com o campo em {@code errors}. */
public class InvalidTaskException extends RuntimeException {

    private final String field;

    public InvalidTaskException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}

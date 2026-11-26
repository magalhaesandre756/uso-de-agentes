package br.edu.taskmanager.dto;

import br.edu.taskmanager.entity.Task;
import br.edu.taskmanager.entity.TaskPriority;
import br.edu.taskmanager.entity.TaskStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TaskRequest(
        @NotBlank(message = "título é obrigatório")
        @Size(min = Task.TITLE_MIN, max = Task.TITLE_MAX, message = "título deve ter entre {min} e {max} caracteres")
        String title,

        @Size(max = Task.DESCRIPTION_MAX, message = "descrição deve ter no máximo {max} caracteres")
        String description,

        @NotNull(message = "status é obrigatório")
        TaskStatus status,

        @NotNull(message = "prioridade é obrigatória")
        TaskPriority priority) {
}

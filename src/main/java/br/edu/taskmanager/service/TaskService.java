package br.edu.taskmanager.service;

import br.edu.taskmanager.dto.TaskRequest;
import br.edu.taskmanager.dto.TaskResponse;
import br.edu.taskmanager.entity.Task;
import br.edu.taskmanager.entity.TaskStatus;
import br.edu.taskmanager.exception.InvalidTaskException;
import br.edu.taskmanager.exception.TaskNotFoundException;
import br.edu.taskmanager.repository.TaskRepository;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

    /** Mais prioritárias primeiro (HIGH, MEDIUM, LOW); empate pela ordem de criação. */
    private static final Comparator<Task> LIST_ORDER = Comparator
            .comparing(Task::getPriority, Comparator.reverseOrder())
            .thenComparing(Task::getId, Comparator.nullsLast(Comparator.naturalOrder()));

    private final TaskRepository repository;

    public TaskService(TaskRepository repository) {
        this.repository = repository;
    }

    /**
     * Lista as tarefas, opcionalmente filtradas. Os filtros são independentes e combináveis:
     * título contém o texto (sem diferenciar maiúsculas) e/ou status igual ao informado.
     * Título nulo ou em branco significa "sem filtro de título".
     */
    @Transactional(readOnly = true)
    public List<TaskResponse> findAll(String title, TaskStatus status) {
        String text = title == null || title.isBlank() ? null : title.strip();
        List<Task> tasks;
        if (text != null && status != null) {
            tasks = repository.findByTitleContainingIgnoreCaseAndStatus(text, status);
        } else if (text != null) {
            tasks = repository.findByTitleContainingIgnoreCase(text);
        } else if (status != null) {
            tasks = repository.findByStatus(status);
        } else {
            tasks = repository.findAll();
        }
        return tasks.stream().sorted(LIST_ORDER).map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public TaskResponse findById(Long id) {
        return toResponse(findEntity(id));
    }

    @Transactional
    public TaskResponse create(TaskRequest request) {
        Task task = new Task(normalizeTitle(request.title()), normalizeDescription(request.description()),
                request.status(), request.priority());
        return toResponse(repository.save(task));
    }

    @Transactional
    public TaskResponse update(Long id, TaskRequest request) {
        String title = normalizeTitle(request.title());
        String description = normalizeDescription(request.description());
        Task task = findEntity(id);
        task.update(title, description, request.status(), request.priority());
        return toResponse(task);
    }

    @Transactional
    public void delete(Long id) {
        repository.delete(findEntity(id));
    }

    /**
     * Remove espaços nas pontas e aplica a regra de 3 a 100 caracteres sobre o texto real.
     * Sem isso, "   a" passaria no @Size do DTO, que conta os espaços.
     */
    private static String normalizeTitle(String title) {
        String normalized = title == null ? "" : title.strip();
        if (normalized.length() < Task.TITLE_MIN || normalized.length() > Task.TITLE_MAX) {
            throw new InvalidTaskException("title",
                    "título deve ter entre " + Task.TITLE_MIN + " e " + Task.TITLE_MAX + " caracteres");
        }
        return normalized;
    }

    /** Descrição só com espaços é tratada como ausente. */
    private static String normalizeDescription(String description) {
        if (description == null || description.isBlank()) {
            return null;
        }
        return description.strip();
    }

    private Task findEntity(Long id) {
        return repository.findById(id).orElseThrow(() -> new TaskNotFoundException(id));
    }

    private TaskResponse toResponse(Task task) {
        return new TaskResponse(task.getId(), task.getTitle(), task.getDescription(), task.getStatus(), task.getPriority());
    }
}

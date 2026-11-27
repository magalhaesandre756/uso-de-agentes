package br.edu.taskmanager.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import br.edu.taskmanager.dto.TaskRequest;
import br.edu.taskmanager.dto.TaskResponse;
import br.edu.taskmanager.entity.Task;
import br.edu.taskmanager.entity.TaskPriority;
import br.edu.taskmanager.entity.TaskStatus;
import br.edu.taskmanager.exception.InvalidTaskException;
import br.edu.taskmanager.exception.TaskNotFoundException;
import br.edu.taskmanager.repository.TaskRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;

class TaskServiceTest {

    @Mock TaskRepository repository;
    @InjectMocks TaskService service;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
    }

    /** Cria uma tarefa com id, simulando o que o banco devolveria. */
    private static Task taskWithId(long id, String title, TaskPriority priority) {
        Task task = new Task(title, null, TaskStatus.PENDING, priority);
        ReflectionTestUtils.setField(task, "id", id);
        return task;
    }

    @Test
    void shouldCreateTaskWhenInputIsValid() {
        // Arrange
        Task task = new Task("Estudar Copilot", "Laboratório", TaskStatus.PENDING, TaskPriority.MEDIUM);
        when(repository.save(any(Task.class))).thenReturn(task);

        // Act
        var result = service.create(new TaskRequest("Estudar Copilot", "Laboratório", TaskStatus.PENDING, TaskPriority.MEDIUM));

        // Assert
        assertEquals("Estudar Copilot", result.title());
        verify(repository).save(any(Task.class));
    }

    @Test
    void shouldPersistPriorityWhenCreatingTask() {
        // Arrange
        when(repository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);

        // Act
        var result = service.create(new TaskRequest("Corrigir bug", "Urgente", TaskStatus.PENDING, TaskPriority.HIGH));

        // Assert
        verify(repository).save(captor.capture());
        assertEquals(TaskPriority.HIGH, captor.getValue().getPriority());
        assertEquals(TaskPriority.HIGH, result.priority());
    }

    @Test
    void shouldTrimTitleAndDescriptionWhenCreating() {
        // Arrange
        when(repository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        var result = service.create(new TaskRequest("  Estudar Java  ", "  Ler o capítulo 3 ", TaskStatus.PENDING, TaskPriority.LOW));

        // Assert
        assertEquals("Estudar Java", result.title());
        assertEquals("Ler o capítulo 3", result.description());
    }

    @Test
    void shouldStoreNullDescriptionWhenDescriptionIsBlank() {
        // Arrange
        when(repository.save(any(Task.class))).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        var result = service.create(new TaskRequest("Estudar Java", "    ", TaskStatus.PENDING, TaskPriority.LOW));

        // Assert
        assertNull(result.description());
    }

    @Test
    void shouldRejectTitleShorterThanThreeCharactersAfterTrim() {
        // Arrange
        var request = new TaskRequest("   a", null, TaskStatus.PENDING, TaskPriority.LOW);

        // Act
        var ex = assertThrows(InvalidTaskException.class, () -> service.create(request));

        // Assert
        assertEquals("title", ex.getField());
        verify(repository, never()).save(any());
    }

    @Test
    void shouldReturnPriorityWhenFindingById() {
        // Arrange
        Task task = new Task("Ler documentação", null, TaskStatus.IN_PROGRESS, TaskPriority.LOW);
        when(repository.findById(1L)).thenReturn(Optional.of(task));

        // Act
        var result = service.findById(1L);

        // Assert
        assertEquals(TaskPriority.LOW, result.priority());
        assertEquals(TaskStatus.IN_PROGRESS, result.status());
    }

    @Test
    void shouldListTasksOrderedByPriorityThenCreationOrder() {
        // Arrange
        when(repository.findAll()).thenReturn(List.of(
                taskWithId(1, "Baixa antiga", TaskPriority.LOW),
                taskWithId(2, "Alta antiga", TaskPriority.HIGH),
                taskWithId(3, "Média", TaskPriority.MEDIUM),
                taskWithId(4, "Alta nova", TaskPriority.HIGH)));

        // Act
        var result = service.findAll(null, null);

        // Assert
        assertEquals(List.of("Alta antiga", "Alta nova", "Média", "Baixa antiga"),
                result.stream().map(TaskResponse::title).toList());
    }

    @Test
    void shouldListAllTasksWhenNoFilterIsGiven() {
        // Arrange
        when(repository.findAll()).thenReturn(List.of(taskWithId(1, "Estudar Copilot", TaskPriority.LOW)));

        // Act
        var result = service.findAll(null, null);

        // Assert
        assertEquals(1, result.size());
        verify(repository).findAll();
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldFilterByTitleOnlyIgnoringSurroundingSpaces() {
        // Arrange
        when(repository.findByTitleContainingIgnoreCase("copilot"))
                .thenReturn(List.of(taskWithId(1, "Estudar Copilot", TaskPriority.LOW)));

        // Act
        var result = service.findAll("  copilot  ", null);

        // Assert
        assertEquals("Estudar Copilot", result.get(0).title());
        verify(repository).findByTitleContainingIgnoreCase("copilot");
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldFilterByStatusOnly() {
        // Arrange
        when(repository.findByStatus(TaskStatus.DONE)).thenReturn(List.of());

        // Act
        var result = service.findAll(null, TaskStatus.DONE);

        // Assert
        assertTrue(result.isEmpty());
        verify(repository).findByStatus(TaskStatus.DONE);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldCombineTitleAndStatusFilters() {
        // Arrange
        when(repository.findByTitleContainingIgnoreCaseAndStatus("copilot", TaskStatus.PENDING))
                .thenReturn(List.of(taskWithId(1, "Estudar Copilot", TaskPriority.LOW)));

        // Act
        var result = service.findAll("copilot", TaskStatus.PENDING);

        // Assert
        assertEquals(1, result.size());
        verify(repository).findByTitleContainingIgnoreCaseAndStatus("copilot", TaskStatus.PENDING);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldIgnoreBlankTitleFilter() {
        // Arrange
        when(repository.findByStatus(TaskStatus.PENDING)).thenReturn(List.of());

        // Act
        service.findAll("   ", TaskStatus.PENDING);

        // Assert
        verify(repository).findByStatus(TaskStatus.PENDING);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldKeepPriorityOrderWhenFiltering() {
        // Arrange
        when(repository.findByTitleContainingIgnoreCase("copilot")).thenReturn(List.of(
                taskWithId(1, "Copilot baixa", TaskPriority.LOW),
                taskWithId(2, "Copilot alta", TaskPriority.HIGH)));

        // Act
        var result = service.findAll("copilot", null);

        // Assert
        assertEquals(List.of("Copilot alta", "Copilot baixa"), result.stream().map(TaskResponse::title).toList());
    }

    @Test
    void shouldThrowWhenTaskDoesNotExist() {
        // Arrange
        when(repository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThrows(TaskNotFoundException.class, () -> service.findById(99L));
    }

    @Test
    void shouldDeleteExistingTask() {
        // Arrange
        Task task = new Task("Tarefa válida", "Descrição", TaskStatus.PENDING, TaskPriority.MEDIUM);
        when(repository.findById(1L)).thenReturn(Optional.of(task));

        // Act
        service.delete(1L);

        // Assert
        verify(repository).delete(task);
    }

    @Test
    void shouldThrowWhenDeletingTaskThatDoesNotExist() {
        // Arrange
        when(repository.findById(99L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThrows(TaskNotFoundException.class, () -> service.delete(99L));
        verify(repository, never()).delete(any());
    }

    @Test
    void shouldUpdateExistingTask() {
        // Arrange
        Task task = new Task("Título antigo", "Descrição", TaskStatus.PENDING, TaskPriority.LOW);
        when(repository.findById(1L)).thenReturn(Optional.of(task));

        // Act
        var result = service.update(1L, new TaskRequest("Título novo", "Nova descrição", TaskStatus.DONE, TaskPriority.HIGH));

        // Assert
        assertEquals(TaskStatus.DONE, result.status());
        assertEquals("Título novo", result.title());
        assertEquals(TaskPriority.HIGH, result.priority());
        assertEquals(TaskPriority.HIGH, task.getPriority());
    }

    @Test
    void shouldKeepTaskUnchangedWhenUpdatingWithInvalidTitle() {
        // Arrange
        Task task = new Task("Título antigo", "Descrição", TaskStatus.PENDING, TaskPriority.LOW);
        when(repository.findById(1L)).thenReturn(Optional.of(task));
        var request = new TaskRequest("  x  ", null, TaskStatus.DONE, TaskPriority.HIGH);

        // Act
        assertThrows(InvalidTaskException.class, () -> service.update(1L, request));

        // Assert
        assertEquals("Título antigo", task.getTitle());
        assertEquals(TaskStatus.PENDING, task.getStatus());
    }

    @Test
    void shouldThrowWhenUpdatingTaskThatDoesNotExist() {
        // Arrange
        when(repository.findById(99L)).thenReturn(Optional.empty());
        var request = new TaskRequest("Título novo", null, TaskStatus.DONE, TaskPriority.HIGH);

        // Act + Assert
        assertThrows(TaskNotFoundException.class, () -> service.update(99L, request));
    }
}

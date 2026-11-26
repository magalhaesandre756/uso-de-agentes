package br.edu.taskmanager.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import br.edu.taskmanager.dto.TaskRequest;
import br.edu.taskmanager.entity.Task;
import br.edu.taskmanager.entity.TaskPriority;
import br.edu.taskmanager.entity.TaskStatus;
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

class TaskServiceTest {

    @Mock TaskRepository repository;
    @InjectMocks TaskService service;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);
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
    void shouldReturnPriorityOfEveryTaskWhenListing() {
        // Arrange
        when(repository.findAll()).thenReturn(List.of(
                new Task("Tarefa A", null, TaskStatus.PENDING, TaskPriority.LOW),
                new Task("Tarefa B", null, TaskStatus.DONE, TaskPriority.HIGH)));

        // Act
        var result = service.findAll();

        // Assert
        assertEquals(2, result.size());
        assertEquals(TaskPriority.LOW, result.get(0).priority());
        assertEquals(TaskPriority.HIGH, result.get(1).priority());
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
    void shouldThrowWhenUpdatingTaskThatDoesNotExist() {
        // Arrange
        when(repository.findById(99L)).thenReturn(Optional.empty());
        var request = new TaskRequest("Título novo", null, TaskStatus.DONE, TaskPriority.HIGH);

        // Act + Assert
        assertThrows(TaskNotFoundException.class, () -> service.update(99L, request));
    }
}

package br.edu.taskmanager.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.edu.taskmanager.entity.Task;
import br.edu.taskmanager.entity.TaskPriority;
import br.edu.taskmanager.entity.TaskStatus;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

/** Testa o mapeamento JPA contra o H2 real (sem mocks). */
@DataJpaTest
class TaskRepositoryTest {

    @Autowired TaskRepository repository;
    @Autowired EntityManager entityManager;

    @Test
    void shouldPersistAndReadPriority() {
        // Arrange
        Task saved = repository.saveAndFlush(new Task("Estudar JPA", null, TaskStatus.PENDING, TaskPriority.HIGH));
        entityManager.clear();

        // Act
        Task found = repository.findById(saved.getId()).orElseThrow();

        // Assert
        assertEquals(TaskPriority.HIGH, found.getPriority());
    }

    @Test
    void shouldStorePriorityAsTextInDatabase() {
        // Arrange
        Task saved = repository.saveAndFlush(new Task("Estudar JPA", null, TaskStatus.PENDING, TaskPriority.MEDIUM));

        // Act
        Object stored = entityManager
                .createNativeQuery("select priority from tasks where id = :id")
                .setParameter("id", saved.getId())
                .getSingleResult();

        // Assert: texto, e não o número do enum (que mudaria se a ordem do enum mudasse)
        assertEquals("MEDIUM", stored);
    }

    @Test
    void shouldRejectTaskWithoutPriority() {
        // Arrange
        Task task = new Task("Sem prioridade", null, TaskStatus.PENDING, null);

        // Act + Assert
        assertThrows(DataIntegrityViolationException.class, () -> repository.saveAndFlush(task));
    }

    private void saveAll(Task... tasks) {
        repository.saveAllAndFlush(List.of(tasks));
    }

    private static List<String> titles(List<Task> tasks) {
        return tasks.stream().map(Task::getTitle).sorted().toList();
    }

    @Test
    void shouldFindByTitleIgnoringCase() {
        // Arrange
        saveAll(new Task("Estudar Copilot", null, TaskStatus.PENDING, TaskPriority.LOW),
                new Task("Revisar COPILOT chat", null, TaskStatus.DONE, TaskPriority.LOW),
                new Task("Ler sobre Java", null, TaskStatus.PENDING, TaskPriority.LOW));

        // Act
        List<Task> found = repository.findByTitleContainingIgnoreCase("copilot");

        // Assert
        assertEquals(List.of("Estudar Copilot", "Revisar COPILOT chat"), titles(found));
    }

    @Test
    void shouldCombineTitleAndStatus() {
        // Arrange
        saveAll(new Task("Estudar Copilot", null, TaskStatus.PENDING, TaskPriority.LOW),
                new Task("Revisar COPILOT chat", null, TaskStatus.DONE, TaskPriority.LOW),
                new Task("Ler sobre Java", null, TaskStatus.PENDING, TaskPriority.LOW));

        // Act
        List<Task> found = repository.findByTitleContainingIgnoreCaseAndStatus("copilot", TaskStatus.PENDING);

        // Assert
        assertEquals(List.of("Estudar Copilot"), titles(found));
    }

    @Test
    void shouldFindByStatus() {
        // Arrange
        saveAll(new Task("Estudar Copilot", null, TaskStatus.PENDING, TaskPriority.LOW),
                new Task("Revisar COPILOT chat", null, TaskStatus.DONE, TaskPriority.LOW));

        // Act
        List<Task> found = repository.findByStatus(TaskStatus.DONE);

        // Assert
        assertEquals(List.of("Revisar COPILOT chat"), titles(found));
    }

    @Test
    void shouldTreatPercentSignAsLiteralTextInTitleSearch() {
        // Arrange
        saveAll(new Task("Progresso 100%", null, TaskStatus.PENDING, TaskPriority.LOW),
                new Task("Outra tarefa", null, TaskStatus.PENDING, TaskPriority.LOW));

        // Act: se "%" fosse curinga, encontraria as duas
        List<Task> found = repository.findByTitleContainingIgnoreCase("%");

        // Assert
        assertEquals(List.of("Progresso 100%"), titles(found));
    }
}

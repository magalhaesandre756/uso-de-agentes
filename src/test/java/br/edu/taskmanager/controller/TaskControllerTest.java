package br.edu.taskmanager.controller;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.taskmanager.dto.TaskRequest;
import br.edu.taskmanager.dto.TaskResponse;
import br.edu.taskmanager.entity.TaskPriority;
import br.edu.taskmanager.entity.TaskStatus;
import br.edu.taskmanager.exception.InvalidTaskException;
import br.edu.taskmanager.exception.TaskNotFoundException;
import br.edu.taskmanager.service.TaskService;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Testa a camada HTTP: validação de entrada, códigos de status e formato JSON dos erros. */
@WebMvcTest(TaskController.class)
class TaskControllerTest {

    private static final String VALID_JSON = """
            {"title":"Estudar Copilot","status":"PENDING","priority":"HIGH"}""";

    @Autowired MockMvc mvc;
    @MockitoBean TaskService service;

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder builder, String body) {
        return builder.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static TaskResponse response(long id, TaskPriority priority) {
        return new TaskResponse(id, "Estudar Copilot", null, TaskStatus.PENDING, priority);
    }

    // ---------- GET ----------

    @Test
    void shouldReturn200WithTaskListWhenListing() throws Exception {
        // Arrange
        when(service.findAll(null, null)).thenReturn(List.of(response(2, TaskPriority.HIGH), response(1, TaskPriority.LOW)));

        // Act + Assert
        mvc.perform(get("/api/tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].priority").value("HIGH"));
    }

    @Test
    void shouldPassTitleAndStatusFiltersToService() throws Exception {
        // Arrange
        when(service.findAll("copilot", TaskStatus.PENDING)).thenReturn(List.of(response(1, TaskPriority.HIGH)));

        // Act + Assert
        mvc.perform(get("/api/tasks").param("title", "copilot").param("status", "PENDING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        verify(service).findAll("copilot", TaskStatus.PENDING);
    }

    @Test
    void shouldAcceptTitleFilterAlone() throws Exception {
        // Act + Assert
        mvc.perform(get("/api/tasks").param("title", "copilot")).andExpect(status().isOk());
        verify(service).findAll("copilot", null);
    }

    @Test
    void shouldAcceptStatusFilterAlone() throws Exception {
        // Act + Assert
        mvc.perform(get("/api/tasks").param("status", "DONE")).andExpect(status().isOk());
        verify(service).findAll(null, TaskStatus.DONE);
    }

    @Test
    void shouldReturn400WithAllowedValuesWhenStatusFilterIsInvalid() throws Exception {
        // Act + Assert
        mvc.perform(get("/api/tasks").param("status", "FEITO"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Dados inválidos"))
                .andExpect(jsonPath("$.errors.status").value("valor inválido; use um de: PENDING, IN_PROGRESS, DONE"));
        verify(service, never()).findAll(any(), any());
    }

    @Test
    void shouldReturn404AsApiErrorWhenTaskDoesNotExist() throws Exception {
        // Arrange
        when(service.findById(99L)).thenThrow(new TaskNotFoundException(99L));

        // Act + Assert
        mvc.perform(get("/api/tasks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Tarefa não encontrada: 99"));
    }

    @Test
    void shouldReturn400AsApiErrorWhenIdIsNotNumeric() throws Exception {
        // Act + Assert
        mvc.perform(get("/api/tasks/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Dados inválidos"))
                .andExpect(jsonPath("$.errors.id").value("deve ser um número"));
    }

    @Test
    void shouldReturn404AsApiErrorWhenRouteDoesNotExist() throws Exception {
        // Act + Assert
        mvc.perform(get("/api/task"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Recurso não encontrado"));
    }

    // ---------- POST ----------

    @Test
    void shouldReturn201WithPriorityWhenInputIsValid() throws Exception {
        // Arrange
        when(service.create(any(TaskRequest.class))).thenReturn(response(1, TaskPriority.HIGH));

        // Act + Assert
        mvc.perform(json(post("/api/tasks"), VALID_JSON))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tasks/1"))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void shouldReturn400WhenPriorityIsMissing() throws Exception {
        // Act + Assert
        mvc.perform(json(post("/api/tasks"), """
                        {"title":"Estudar Copilot","status":"PENDING"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.priority").value("prioridade é obrigatória"));
        verify(service, never()).create(any());
    }

    @Test
    void shouldReturn400WithAllowedValuesWhenPriorityIsUnknown() throws Exception {
        // Act + Assert
        mvc.perform(json(post("/api/tasks"), """
                        {"title":"Estudar Copilot","status":"PENDING","priority":"URGENT"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Dados inválidos"))
                .andExpect(jsonPath("$.errors.priority").value("valor inválido; use um de: LOW, MEDIUM, HIGH"));
        verify(service, never()).create(any());
    }

    @Test
    void shouldReturn400WithFieldNameWhenFieldHasWrongType() throws Exception {
        // Act + Assert
        mvc.perform(json(post("/api/tasks"), """
                        {"title":"Estudar Copilot","status":{},"priority":"LOW"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.status").exists());
        verify(service, never()).create(any());
    }

    @Test
    void shouldReturn400WhenTitleIsTooShort() throws Exception {
        // Act + Assert
        mvc.perform(json(post("/api/tasks"), """
                        {"title":"ab","status":"PENDING","priority":"LOW"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").value("título deve ter entre 3 e 100 caracteres"));
        verify(service, never()).create(any());
    }

    @Test
    void shouldReturn400WithFieldWhenServiceRejectsTitle() throws Exception {
        // Arrange
        when(service.create(any(TaskRequest.class)))
                .thenThrow(new InvalidTaskException("title", "título deve ter entre 3 e 100 caracteres"));

        // Act + Assert
        mvc.perform(json(post("/api/tasks"), """
                        {"title":"   a","status":"PENDING","priority":"LOW"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Dados inválidos"))
                .andExpect(jsonPath("$.errors.title").value("título deve ter entre 3 e 100 caracteres"));
    }

    @Test
    void shouldReturn400WithoutInternalDetailsWhenJsonIsMalformed() throws Exception {
        // Act + Assert
        mvc.perform(json(post("/api/tasks"), "{ isto não é json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Dados inválidos"))
                .andExpect(jsonPath("$.errors.body").exists())
                .andExpect(jsonPath("$.trace").doesNotExist());
    }

    @Test
    void shouldReturn415AsApiErrorWhenContentTypeIsMissing() throws Exception {
        // Act + Assert
        mvc.perform(post("/api/tasks").content(VALID_JSON))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.message").value("Tipo de conteúdo não suportado; use application/json"));
    }

    // ---------- PUT ----------

    @Test
    void shouldReturn200WhenUpdatingWithValidInput() throws Exception {
        // Arrange
        when(service.update(eq(1L), any(TaskRequest.class))).thenReturn(response(1, TaskPriority.HIGH));

        // Act + Assert
        mvc.perform(json(put("/api/tasks/1"), VALID_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void shouldReturn400WhenUpdatingWithoutPriority() throws Exception {
        // Act + Assert
        mvc.perform(json(put("/api/tasks/1"), """
                        {"title":"Estudar Copilot","status":"DONE"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.priority").value("prioridade é obrigatória"));
        verify(service, never()).update(any(), any());
    }

    @Test
    void shouldReturn404WhenUpdatingTaskThatDoesNotExist() throws Exception {
        // Arrange
        when(service.update(eq(99L), any(TaskRequest.class))).thenThrow(new TaskNotFoundException(99L));

        // Act + Assert
        mvc.perform(json(put("/api/tasks/99"), VALID_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Tarefa não encontrada: 99"));
    }

    // ---------- DELETE ----------

    @Test
    void shouldReturn204WhenDeletingExistingTask() throws Exception {
        // Act + Assert
        mvc.perform(delete("/api/tasks/1"))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verify(service).delete(1L);
    }

    @Test
    void shouldReturn404WhenDeletingTaskThatDoesNotExist() throws Exception {
        // Arrange
        doThrow(new TaskNotFoundException(99L)).when(service).delete(99L);

        // Act + Assert
        mvc.perform(delete("/api/tasks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    // ---------- Erros genéricos ----------

    @Test
    void shouldReturn405AsApiErrorWhenMethodIsNotSupported() throws Exception {
        // Act + Assert
        mvc.perform(json(patch("/api/tasks/1"), VALID_JSON))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.message").value("Método HTTP não suportado para este recurso"));
    }

    @Test
    void shouldReturn500WithoutInternalDetailsWhenUnexpectedErrorOccurs() throws Exception {
        // Arrange
        when(service.findAll(null, null)).thenThrow(new IllegalStateException("falha interna: conexão jdbc:h2:mem:taskdb"));

        // Act + Assert
        mvc.perform(get("/api/tasks"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Erro interno do servidor. Tente novamente mais tarde."))
                .andExpect(content().string(not(containsString("jdbc"))));
    }
}

package br.edu.taskmanager.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.taskmanager.dto.TaskRequest;
import br.edu.taskmanager.dto.TaskResponse;
import br.edu.taskmanager.entity.TaskPriority;
import br.edu.taskmanager.entity.TaskStatus;
import br.edu.taskmanager.service.TaskService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Testa a camada HTTP: validação de entrada, códigos de status e formato JSON dos erros. */
@WebMvcTest(TaskController.class)
class TaskControllerTest {

    @Autowired MockMvc mvc;
    @MockitoBean TaskService service;

    @Test
    void shouldReturn201WithPriorityWhenInputIsValid() throws Exception {
        // Arrange
        when(service.create(any(TaskRequest.class)))
                .thenReturn(new TaskResponse(1L, "Estudar Copilot", null, TaskStatus.PENDING, TaskPriority.HIGH));

        // Act + Assert
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Estudar Copilot","status":"PENDING","priority":"HIGH"}"""))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/tasks/1"))
                .andExpect(jsonPath("$.priority").value("HIGH"));
    }

    @Test
    void shouldReturn400WhenPriorityIsMissing() throws Exception {
        // Act + Assert
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Estudar Copilot","status":"PENDING"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.priority").exists());
        verify(service, never()).create(any());
    }

    @Test
    void shouldReturn400WithAllowedValuesWhenPriorityIsUnknown() throws Exception {
        // Act + Assert
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Estudar Copilot","status":"PENDING","priority":"URGENT"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Dados inválidos"))
                .andExpect(jsonPath("$.errors.priority").value("valor inválido; use um de: LOW, MEDIUM, HIGH"));
        verify(service, never()).create(any());
    }

    @Test
    void shouldReturn400WhenTitleIsTooShort() throws Exception {
        // Act + Assert
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"ab","status":"PENDING","priority":"LOW"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists());
    }

    @Test
    void shouldReturn400WithoutInternalDetailsWhenJsonIsMalformed() throws Exception {
        // Act + Assert
        mvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content("{ isto não é json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Dados inválidos"))
                .andExpect(jsonPath("$.trace").doesNotExist());
    }
}

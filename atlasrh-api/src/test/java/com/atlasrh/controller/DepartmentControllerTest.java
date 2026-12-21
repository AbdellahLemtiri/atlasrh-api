package com.atlasrh.controller;

import com.atlasrh.dto.request.DepartmentRequestDTO;
import com.atlasrh.dto.response.DepartmentResponseDTO;
import com.atlasrh.exception.BusinessException;
import com.atlasrh.exception.ResourceNotFoundException;
import com.atlasrh.service.DepartmentService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(DepartmentController.class)
@AutoConfigureMockMvc(addFilters = false)
class DepartmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @MockitoBean
    private DepartmentService departmentService;

    @Test
    @DisplayName("POST /api/departments retourner 201 Created avec le JSON du département")
    void shouldReturn201WhenCreatingValidDepartment() throws Exception {
        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Informatique");
        requestDTO.setDescription("Pôle développement et infrastructure");

        DepartmentResponseDTO responseDTO = new DepartmentResponseDTO();
        responseDTO.setId(1L);
        responseDTO.setName("Informatique");
        responseDTO.setDescription("Pôle développement et infrastructure");

        when(departmentService.createDepartment(any(DepartmentRequestDTO.class))).thenReturn(responseDTO);

        mockMvc.perform(post("/api/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDTO)))
                .andExpect(status().isCreated())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1L))
                .andExpect(jsonPath("$.name").value("Informatique"))
                .andExpect(jsonPath("$.description").value("Pôle développement et infrastructure"));
    }

    @Test
    @DisplayName("POST /api/departments retourner 400 Bad Request si le nom est vide")
    void shouldReturn400WhenDepartmentNameIsBlank() throws Exception {
        DepartmentRequestDTO invalidRequest = new DepartmentRequestDTO();
        invalidRequest.setName("");
        invalidRequest.setDescription("Description sans nom");

        mockMvc.perform(post("/api/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(invalidRequest)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors.name").value("Le nom du département est obligatoire"));
    }

    @Test
    @DisplayName("POST /api/departments - Devrait retourner 409 Conflict si le nom existe déjà")
    void shouldReturn409WhenDepartmentNameAlreadyExists() throws Exception {
        DepartmentRequestDTO requestDTO = new DepartmentRequestDTO();
        requestDTO.setName("Finance");

        when(departmentService.createDepartment(any(DepartmentRequestDTO.class)))
                .thenThrow(new BusinessException("Un département avec ce nom existe déjà"));

        mockMvc.perform(post("/api/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestDTO)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.message").value("Un département avec ce nom existe déjà"));
    }


    @Test
    @DisplayName("GET /api/departments/{id}  retourner 404 Not Found si l'ID n'existe pas")
    void shouldReturn404WhenDepartmentNotFound() throws Exception {
        when(departmentService.getDepartmentById(999L))
                .thenThrow(new ResourceNotFoundException("Département introuvable avec l'id: 999"));

        mockMvc.perform(get("/api/departments/{id}", 999L))
                .andExpect(status().isNotFound()) // Vérifie HTTP 404
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Département introuvable avec l'id: 999"));
    }


    @Test
    @DisplayName("GET /api/departments   retourner 200 OK avec la liste des départements")
    void shouldReturn200WithDepartmentsList() throws Exception {
        DepartmentResponseDTO dept1 = new DepartmentResponseDTO();
        dept1.setId(1L);
        dept1.setName("IT");

        DepartmentResponseDTO dept2 = new DepartmentResponseDTO();
        dept2.setId(2L);
        dept2.setName("RH");

        when(departmentService.getAllDepartments()).thenReturn(List.of(dept1, dept2));

        mockMvc.perform(get("/api/departments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.size()").value(2))
                .andExpect(jsonPath("$[0].name").value("IT"))
                .andExpect(jsonPath("$[1].name").value("RH"));
    }
}
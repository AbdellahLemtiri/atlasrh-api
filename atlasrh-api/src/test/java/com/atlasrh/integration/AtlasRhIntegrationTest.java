package com.atlasrh.integration;

import com.atlasrh.dto.request.DepartmentRequestDTO;
import com.atlasrh.dto.request.EmployeeRequestDTO;
import com.atlasrh.dto.request.LeaveDecisionRequestDTO;
import com.atlasrh.dto.request.LeaveRequestCreateDTO;
import com.atlasrh.entity.LeaveType;
import com.atlasrh.entity.enums.LeaveStatus;
import com.atlasrh.repository.*;
import com.atlasrh.security.JwtService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
class AtlasRhIntegrationTest {

    @TestConfiguration
    static class FallbackJwtTestConfig {
        @Bean
        @ConditionalOnMissingBean(JwtService.class)
        JwtService fallbackJwtService() {
            return employee -> "test-jwt-token";
        }
    }

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    private LeaveRequestRepository leaveRequestRepository;

    @Autowired
    private ContractRepository contractRepository;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private LeaveTypeRepository leaveTypeRepository;

    private LeaveType annualLeaveType;

    @BeforeEach
    void setUp() {
         leaveRequestRepository.deleteAll();
        contractRepository.deleteAll();
         employeeRepository.findAll().forEach(emp -> {
            emp.setManager(null);
            employeeRepository.save(emp);
        });
        employeeRepository.deleteAll();
        departmentRepository.deleteAll();
        leaveTypeRepository.deleteAll();
        annualLeaveType = leaveTypeRepository.save(
                LeaveType.builder()
                        .name("Congé Annuel")
                        .defaultDaysPerYear(22)
                        .build()
        );
    }


    @Test
    @DisplayName("E2E - Créer un employé, soumettre un congé, l'approuver et vérifier la mise à jour du solde")
    void shouldCompleteFullLeaveApprovalWorkflowAndDeductBalance() throws Exception {
        DepartmentRequestDTO deptDto = new DepartmentRequestDTO();
        deptDto.setName("Ingénierie Logicielle");
        deptDto.setDescription("Développement Backend et Frontend");

        MvcResult deptResult = mockMvc.perform(post("/api/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deptDto)))
                .andExpect(status().isCreated())
                .andReturn();

        Long departmentId = extractId(deptResult);

        EmployeeRequestDTO managerDto = new EmployeeRequestDTO();
        managerDto.setMatricule("MGR-100");
        managerDto.setFirstName("Nadia");
        managerDto.setLastName("Mansouri");
        managerDto.setEmail("nadia.mansouri@atlasrh.com");
        managerDto.setPosition("Engineering Manager");
        managerDto.setHireDate(LocalDate.of(2020, 2, 1));
        managerDto.setDepartmentId(departmentId);

        MvcResult managerResult = mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(managerDto)))
                .andExpect(status().isCreated())
                .andReturn();

        Long managerId = extractId(managerResult);

        EmployeeRequestDTO empDto = new EmployeeRequestDTO();
        empDto.setMatricule("EMP-200");
        empDto.setFirstName("Yassine");
        empDto.setLastName("Berrada");
        empDto.setEmail("yassine.berrada@atlasrh.com");
        empDto.setPosition("Développeur Full-Stack");
        empDto.setHireDate(LocalDate.of(2023, 6, 15));
        empDto.setDepartmentId(departmentId);
        empDto.setManagerId(managerId);

        MvcResult empResult = mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(empDto)))
                .andExpect(status().isCreated())
                .andReturn();

        Long employeeId = extractId(empResult);

        LeaveRequestCreateDTO leaveDto = new LeaveRequestCreateDTO();
        leaveDto.setLeaveTypeId(annualLeaveType.getId());
        leaveDto.setStartDate(LocalDate.of(2026, 11, 9));
        leaveDto.setEndDate(LocalDate.of(2026, 11, 13));
        leaveDto.setReason("Congé personnel");

        MvcResult leaveResult = mockMvc.perform(post("/api/employee/{employeeId}/leave-requests", employeeId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(leaveDto)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("EN_ATTENTE"))
                .andExpect(jsonPath("$.businessDaysCount").value(5))
                .andReturn();

        Long requestId = extractId(leaveResult);

        LeaveDecisionRequestDTO decisionDto = new LeaveDecisionRequestDTO();
        decisionDto.setStatus(LeaveStatus.APPROUVEE);
        decisionDto.setComment("Bon congé");

        mockMvc.perform(patch("/api/manager/leave-requests/{requestId}/decision", requestId)
                        .principal(new UsernamePasswordAuthenticationToken("nadia.mansouri@atlasrh.com", null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(decisionDto)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROUVEE"));

        mockMvc.perform(get("/api/employee/{employeeId}/leave-balances", employeeId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].defaultDaysPerYear").value(22))
                .andExpect(jsonPath("$[0].approvedDays").value(5))
                .andExpect(jsonPath("$[0].remainingBalance").value(17));
    }



    @Test
    @DisplayName("E2E - Refuser la suppression d'un département qui contient encore des employés (409 Conflict)")
    void shouldRejectDeletionOfDepartmentWithEmployees() throws Exception {
        //  Créer un département
        DepartmentRequestDTO deptDto = new DepartmentRequestDTO();
        deptDto.setName("Finance & Comptabilité");
        deptDto.setDescription("Gestion financière");

        MvcResult deptResult = mockMvc.perform(post("/api/departments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(deptDto)))
                .andExpect(status().isCreated())
                .andReturn();

        Long departmentId = extractId(deptResult);

        EmployeeRequestDTO empDto = new EmployeeRequestDTO();
        empDto.setMatricule("FIN-001");
        empDto.setFirstName("Salma");
        empDto.setLastName("Idrissi");
        empDto.setEmail("salma.idrissi@atlasrh.com");
        empDto.setPosition("Comptable");
        empDto.setHireDate(LocalDate.of(2022, 4, 1));
        empDto.setDepartmentId(departmentId);

        mockMvc.perform(post("/api/employees")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(empDto)))
                .andExpect(status().isCreated());

        mockMvc.perform(delete("/api/departments/{id}", departmentId))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Impossible de supprimer un département contenant des employés"));

        assertThat(departmentRepository.findById(departmentId)).isPresent();
    }

    // Méthode utilitaire pour extraire l'ID depuis la réponse JSON
    private Long extractId(MvcResult result) throws Exception {
        String jsonResponse = result.getResponse().getContentAsString();
        JsonNode node = objectMapper.readTree(jsonResponse);
        return node.get("id").asLong();
    }
}
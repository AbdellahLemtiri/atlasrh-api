package com.atlasrh.service;

import com.atlasrh.dto.request.LeaveRequestCreateDTO;
import com.atlasrh.dto.response.LeaveRequestResponseDTO;
import com.atlasrh.entity.Employee;
import com.atlasrh.entity.LeaveRequest;
import com.atlasrh.entity.LeaveType;
import com.atlasrh.entity.enums.LeaveStatus;
import com.atlasrh.exception.BusinessException;
import com.atlasrh.mapper.LeaveRequestMapper;
import com.atlasrh.repository.EmployeeRepository;
import com.atlasrh.repository.LeaveRequestRepository;
import com.atlasrh.repository.LeaveTypeRepository;
import com.atlasrh.service.impl.EmployeeLeaveServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmployeeLeaveServiceImplTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private LeaveTypeRepository leaveTypeRepository;

    @Mock
    private LeaveRequestMapper leaveRequestMapper;

    @InjectMocks
    private EmployeeLeaveServiceImpl employeeLeaveService;

    private Employee employee;
    private LeaveType annualType;

    @BeforeEach
    void setUp() {
        employee = Employee.builder().id(2L).firstName("Ali").lastName("Tazi").hireDate(LocalDate.of(2022, 1, 1)).build();
        annualType = LeaveType.builder().id(1L).name("Annuel").defaultDaysPerYear(22).build();
    }

    @Test
    @DisplayName("Devrait refuser la création d'une demande si le solde restant est dépassé")
    void shouldThrowBusinessExceptionWhenLeaveBalanceExceeded() {
        LeaveRequestCreateDTO dto = new LeaveRequestCreateDTO();
        dto.setLeaveTypeId(1L);
        dto.setStartDate(LocalDate.of(2026, 11, 9));
        dto.setEndDate(LocalDate.of(2026, 11, 13)); // 5 jours ouvrés
        dto.setReason("Voyage");

        when(employeeRepository.findById(2L)).thenReturn(Optional.of(employee));
        when(leaveTypeRepository.findById(1L)).thenReturn(Optional.of(annualType));
        when(leaveRequestRepository.hasOverlappingRequests(anyLong(), any(), any())).thenReturn(false);
        when(leaveRequestRepository.countApprovedDaysByYearAndType(2L, 1L, 2026)).thenReturn(20);


        BusinessException ex = assertThrows(BusinessException.class,
                () -> employeeLeaveService.createLeaveRequest(2L, dto));
        assertThat(ex.getMessage()).contains("Solde insuffisant");
        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("Devrait annuler une demande au statut EN_ATTENTE avec succès")
    void shouldCancelPendingRequestSuccessfully() {
        // GIVEN
        LeaveRequest request = LeaveRequest.builder().id(5L).status(LeaveStatus.EN_ATTENTE).employee(employee).build();
        LeaveRequestResponseDTO responseDTO = new LeaveRequestResponseDTO();
        responseDTO.setStatus(LeaveStatus.ANNULEE);

        when(leaveRequestRepository.findById(5L)).thenReturn(Optional.of(request));
        when(leaveRequestRepository.save(request)).thenReturn(request);
        when(leaveRequestMapper.toResponseDTO(request)).thenReturn(responseDTO);

        LeaveRequestResponseDTO result = employeeLeaveService.cancelLeaveRequest(2L, 5L);

        assertThat(result.getStatus()).isEqualTo(LeaveStatus.ANNULEE);
        verify(leaveRequestRepository).save(request);
    }

    @Test
    @DisplayName("Devrait refuser l'annulation d'une demande déjà APPROUVEE")
    void shouldThrowBusinessExceptionWhenCancellingAlreadyApprovedRequest() {
        LeaveRequest request = LeaveRequest.builder().id(5L).status(LeaveStatus.APPROUVEE).employee(employee).build();
        when(leaveRequestRepository.findById(5L)).thenReturn(Optional.of(request));


        assertThrows(BusinessException.class, () -> employeeLeaveService.cancelLeaveRequest(2L, 5L));
        verify(leaveRequestRepository, never()).save(any());
    }
}
package com.atlasrh.service;

import com.atlasrh.dto.request.LeaveDecisionRequestDTO;
import com.atlasrh.dto.response.LeaveRequestResponseDTO;
import com.atlasrh.entity.Employee;
import com.atlasrh.entity.LeaveRequest;
import com.atlasrh.entity.LeaveType;
import com.atlasrh.entity.enums.LeaveStatus;
import com.atlasrh.exception.BusinessException;
import com.atlasrh.mapper.LeaveRequestMapper;
import org.springframework.security.access.AccessDeniedException;
import com.atlasrh.repository.EmployeeRepository;
import com.atlasrh.repository.LeaveRequestRepository;
import com.atlasrh.service.impl.ManagerServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ManagerLeaveServiceImplTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private EmployeeRepository employeeRepository;

    @Mock
    private LeaveRequestMapper leaveRequestMapper;

    @InjectMocks
    private ManagerServiceImpl managerLeaveService;

    private static final String EMAIL = "nadia@atlasrh.com";
    private Employee manager;
    private Employee employee;
    private LeaveRequest pendingRequest;

    @BeforeEach
    void setUp() {
        manager = Employee.builder().id(1L).firstName("Nadia").lastName("Mansouri").email(EMAIL).build();
        employee = Employee.builder().id(2L).firstName("Ali").lastName("Tazi").manager(manager).build();
        LeaveType annualType = LeaveType.builder().id(1L).name("Annuel").defaultDaysPerYear(22).build();

        pendingRequest = LeaveRequest.builder()
                .id(10L)
                .startDate(LocalDate.of(2026, 11, 9))
                .endDate(LocalDate.of(2026, 11, 13))
                .businessDaysCount(5)
                .status(LeaveStatus.EN_ATTENTE)
                .employee(employee)
                .leaveType(annualType)
                .build();
    }

    @Test
    @DisplayName("Devrait approuver une demande EN_ATTENTE quand le solde est suffisant")
    void shouldApprovePendingRequestWhenBalanceIsSufficient() {
        // GIVEN
        LeaveDecisionRequestDTO dto = new LeaveDecisionRequestDTO();
        dto.setStatus(LeaveStatus.APPROUVEE);

        LeaveRequestResponseDTO responseDTO = new LeaveRequestResponseDTO();
        responseDTO.setStatus(LeaveStatus.APPROUVEE);

        when(employeeRepository.findByEmail(EMAIL)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findById(10L)).thenReturn(Optional.of(pendingRequest));
        when(leaveRequestRepository.countApprovedDaysByYearAndType(2L, 1L, 2026)).thenReturn(5);
        when(leaveRequestRepository.save(pendingRequest)).thenReturn(pendingRequest);
        when(leaveRequestMapper.toResponseDTO(pendingRequest)).thenReturn(responseDTO);


        LeaveRequestResponseDTO result = managerLeaveService.processLeaveDecision(10L, EMAIL, dto);


        assertThat(result.getStatus()).isEqualTo(LeaveStatus.APPROUVEE);
        verify(leaveRequestRepository).save(pendingRequest);
    }

    @Test
    @DisplayName("Devrait refuser le rejet d'une demande sans commentaire obligatoire")
    void shouldThrowBusinessExceptionWhenRejectingWithoutComment() {
        LeaveDecisionRequestDTO dto = new LeaveDecisionRequestDTO();
        dto.setStatus(LeaveStatus.REFUSEE);
        dto.setComment("   ");
        when(employeeRepository.findByEmail(EMAIL)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findById(10L)).thenReturn(Optional.of(pendingRequest));


        assertThrows(BusinessException.class, () -> managerLeaveService.processLeaveDecision(10L, EMAIL, dto));
        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("Devrait refuser une décision hors équipe sans rien modifier")
    void shouldDenyDecisionOutsideTeam() {
        Employee otherManager = Employee.builder().id(99L).email("autre@atlasrh.com").build();
        LeaveDecisionRequestDTO dto = new LeaveDecisionRequestDTO();
        dto.setStatus(LeaveStatus.APPROUVEE);



        when(employeeRepository.findByEmail("autre@atlasrh.com")).thenReturn(Optional.of(otherManager));
        when(leaveRequestRepository.findById(10L)).thenReturn(Optional.of(pendingRequest));


        assertThrows(AccessDeniedException.class,
                () -> managerLeaveService.processLeaveDecision(10L, "autre@atlasrh.com", dto));
        assertThat(pendingRequest.getStatus()).isEqualTo(LeaveStatus.EN_ATTENTE);
        verify(leaveRequestRepository, never()).save(any());
    }

    @Test
    @DisplayName("Devrait lister uniquement les demandes des subordonnés du manager connecté")
    void shouldListOnlyConnectedManagerTeam() {
        when(employeeRepository.findByEmail(EMAIL)).thenReturn(Optional.of(manager));
        when(leaveRequestRepository.findByEmployeeManagerIdAndStatus(1L, LeaveStatus.EN_ATTENTE))
                .thenReturn(List.of(pendingRequest));
        managerLeaveService.getPendingRequestsByManager(EMAIL);
        verify(leaveRequestMapper).toResponseDTOList(List.of(pendingRequest));
    }
}

package com.atlasrh.repository;

import com.atlasrh.entity.Department;
import com.atlasrh.entity.Employee;
import com.atlasrh.entity.LeaveRequest;
import com.atlasrh.entity.LeaveType;
import com.atlasrh.entity.enums.LeaveStatus;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
public class LeaveRequestRepositoryTest {


    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private LeaveRequestRepository leaveRequestRepository;

    private Employee employee;
    private LeaveType annualLeave;


    @BeforeEach
    void setup() {
        Department dept = Department.builder().name("IT").build();
        entityManager.persist(dept);

        employee = Employee.builder()
                .matricule("EMP100")
                .firstName("Omar")
                .lastName("Kadiri")
                .email("omar@atlasrh.com")
                .position("DevOps")
                .hireDate(LocalDate.of(2022, 1, 1))
                .department(dept)
                .build();
        entityManager.persist(employee);

        annualLeave = LeaveType.builder()
                .name("Congé Annuel")
                .defaultDaysPerYear(22)
                .build();
        entityManager.persist(annualLeave);

        LeaveRequest approvedRequest = LeaveRequest.builder()
                .startDate(LocalDate.of(2026, 8, 10))
                .endDate(LocalDate.of(2026, 8, 14))
                .businessDaysCount(5)
                .reason("Vacances été")
                .status(LeaveStatus.APPROUVEE)
                .employee(employee)
                .leaveType(annualLeave)
                .build();
        entityManager.persist(approvedRequest);

        LeaveRequest cancelledRequest = LeaveRequest.builder()
                .startDate(LocalDate.of(2026, 9, 1))
                .endDate(LocalDate.of(2026, 9, 3))
                .businessDaysCount(3)
                .reason("Annulé")
                .status(LeaveStatus.ANNULEE)
                .employee(employee)
                .leaveType(annualLeave)
                .build();
        entityManager.persist(cancelledRequest);

        entityManager.flush();
    }


    @Test
    @DisplayName("Devrait détecter un chevauchement avec une demande active existante")
    void shouldDetectOverlappingLeaveRequest() {
        boolean overLaps = leaveRequestRepository.hasOverlappingRequests(employee.getId(), LocalDate.of(2026, 8, 12), LocalDate.of(2026, 8, 16));

        assertThat(overLaps).isTrue();

    }

    @Test
    @DisplayName("Ne devrait pas détecter de chevauchement si la demande existante a été annulée")
    void shouldNotDetectOverlapWhenExistingRequestIsCancelled() {
        boolean overlaps = leaveRequestRepository.hasOverlappingRequests(
                employee.getId(),
                LocalDate.of(2026, 9, 1),
                LocalDate.of(2026, 9, 3)
        );


        assertThat(overlaps).isFalse();
    }

    @Test
    @DisplayName("les jour ouvré des demandes APPROUVEES pour l'année demandée ")
    void shouldSumOnlyApprovedDaysForGivenYears() {
        int approvedDays = leaveRequestRepository.countApprovedDaysByYearAndType(employee.getId(), annualLeave.getId(), 2026);

        assertThat(approvedDays).isEqualTo(5);
    }


}

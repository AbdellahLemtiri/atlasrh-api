package com.atlasrh.repository;

import com.atlasrh.entity.Department;
import com.atlasrh.entity.Employee;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class EmployeeRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private EmployeeRepository employeeRepository;

    private Department deptIt;
    private Department deptRh;
    private Employee manager;

    @BeforeEach
    void setUp() {
        // 1. Insertion des départements dans H2
        deptIt = Department.builder().name("Informatique").description("Tech").build();
        deptRh = Department.builder().name("Ressources Humaines").description("RH").build();
        entityManager.persist(deptIt);
        entityManager.persist(deptRh);

        manager = Employee.builder()
                .matricule("MGR001")
                .firstName("Youssef")
                .lastName("Bennani")
                .email("youssef.bennani@atlasrh.com")
                .position("Tech Lead")
                .hireDate(LocalDate.of(2020, 3, 1))
                .department(deptIt)
                .build();
        entityManager.persist(manager);

        Employee emp1 = Employee.builder()
                .matricule("EMP001")
                .firstName("Sara")
                .lastName("Alami")
                .email("sara.alami@atlasrh.com")
                .position("Développeuse Backend")
                .hireDate(LocalDate.of(2022, 5, 10))
                .department(deptIt)
                .manager(manager)
                .build();

        Employee emp2 = Employee.builder()
                .matricule("EMP002")
                .firstName("Amine")
                .lastName("Ziani")
                .email("amine.ziani@atlasrh.com")
                .position("Développeur Frontend")
                .hireDate(LocalDate.of(2023, 1, 15))
                .department(deptIt)
                .manager(manager)
                .build();

        Employee emp3 = Employee.builder()
                .matricule("EMP003")
                .firstName("Salma")
                .lastName("Chraibi")
                .email("salma.chraibi@atlasrh.com")
                .position("Chargée RH")
                .hireDate(LocalDate.of(2021, 9, 1))
                .department(deptRh)
                .build();

        entityManager.persist(emp1);
        entityManager.persist(emp2);
        entityManager.persist(emp3);
        entityManager.flush();
    }


    @Test
    @DisplayName("Devrait rechercher les employés par prénom ou nom sans tenir compte de la casse avec pagination")
    void shouldSearchEmployeesByFirstNameOrLastNameIgnoreCaseWithPagination() {
        Pageable pageable = PageRequest.of(0, 1, Sort.by("lastName").ascending());

        Page<Employee> resultPage = employeeRepository
                .findByLastNameContainingIgnoreCaseOrFirstNameContainingIgnoreCase("sa", "sa", pageable);

        assertThat(resultPage.getTotalElements()).isEqualTo(2);
        assertThat(resultPage.getTotalPages()).isEqualTo(2);
        assertThat(resultPage.getContent()).hasSize(1);
        assertThat(resultPage.getContent().get(0).getLastName()).isEqualTo("Alami");
    }


    @Test
    @DisplayName("Devrait filtrer les employés par département avec tri décroissant sur la date d'embauche")
    void shouldFilterEmployeesByDepartmentIdWithSorting() {
        Pageable pageable = PageRequest.of(0, 10, Sort.by("hireDate").descending());

        Page<Employee> itEmployees = employeeRepository.findByDepartmentId(deptIt.getId(), pageable);

        assertThat(itEmployees.getTotalElements()).isEqualTo(3);
        assertThat(itEmployees.getContent().get(0).getFirstName()).isEqualTo("Amine");
        assertThat(itEmployees.getContent().get(2).getFirstName()).isEqualTo("Youssef");
    }


    @Test
    @DisplayName("Devrait retourner uniquement les subordonnés directs d'un manager")
    void shouldFindSubordinatesByManagerId() {
        List<Employee> team = employeeRepository.findByManagerId(manager.getId());

        assertThat(team).hasSize(2);
        assertThat(team).extracting(Employee::getMatricule)
                .containsExactlyInAnyOrder("EMP001", "EMP002");
    }
}
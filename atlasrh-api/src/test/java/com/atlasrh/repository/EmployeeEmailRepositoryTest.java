package com.atlasrh.repository;

import com.atlasrh.entity.Department;
import com.atlasrh.entity.Employee;
import com.atlasrh.entity.enums.Role;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class EmployeeEmailRepositoryTest {

    @Autowired
    private TestEntityManager entityManager;

    @Autowired
    private EmployeeRepository employeeRepository;

    private Employee employee;

    @BeforeEach
    void setUp() {
        Department department = entityManager.persist(Department.builder().name("Informatique").build());
        employee = entityManager.persistAndFlush(Employee.builder()
                .matricule("EMP001")
                .firstName("Sara")
                .lastName("Alami")
                .email("sara.alami@example.com")
                .position("Développeuse")
                .role(Role.MANAGER)
                .passwordHash(new BCryptPasswordEncoder().encode("test-only"))
                .hireDate(LocalDate.of(2022, 5, 10))
                .department(department)
                .build());
        entityManager.clear();
    }

    @Test
    @DisplayName("Retrouver le bon employé par son e-mail")
    void findByEmail_shouldReturnMatchingEmployee() {
        Employee found = employeeRepository.findByEmail(employee.getEmail()).orElseThrow();

        assertThat(found.getId()).isEqualTo(employee.getId());
        assertThat(found.getRole()).isEqualTo(Role.MANAGER);
        assertThat(new BCryptPasswordEncoder().matches("test-only", found.getPasswordHash())).isTrue();
        assertThat(found.getEmail()).isEqualTo(employee.getEmail());
    }

    @Test
    @DisplayName("Retourner un résultat vide pour un e-mail inconnu")
    void findByEmail_shouldReturnEmptyForUnknownEmail() {
        assertThat(employeeRepository.findByEmail("unknown@example.com")).isEmpty();
    }
}

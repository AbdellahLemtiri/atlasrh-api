package com.atlasrh.mapper;

import com.atlasrh.dto.request.EmployeeRequestDTO;
import com.atlasrh.entity.Employee;
import com.atlasrh.entity.enums.Role;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class EmployeeMapperSecurityTest {
    private final EmployeeMapper mapper = new EmployeeMapperImpl();
    @Test
    void creationMappingIgnoresRoleAndPassword() {
        Employee employee = mapper.toEntity(request());
        assertThat(employee.getRole()).isEqualTo(Role.EMPLOYE);
        assertThat(employee.getPasswordHash()).isNull();
    }

    @Test
    void profileUpdateKeepsRoleAndHash() {
        Employee employee = Employee.builder().role(Role.MANAGER).passwordHash("hash-existant").build();
        mapper.updateEntityFromDTO(request(), employee);
        assertThat(employee.getFirstName()).isEqualTo("Sara");
        assertThat(employee.getRole()).isEqualTo(Role.MANAGER);
        assertThat(employee.getPasswordHash()).isEqualTo("hash-existant");
    }

    @Test
    void toStringDoesNotExposeHash() {
        Employee employee = Employee.builder().passwordHash("hash-secret").build();
        assertThat(employee.toString()).doesNotContain("hash-secret");
    }

    private EmployeeRequestDTO request() {
        EmployeeRequestDTO dto = new EmployeeRequestDTO();
        dto.setFirstName("Sara");
        dto.setRole(Role.RH);
        dto.setPassword("nouveau-mot-de-passe");
        return dto;
    }
}

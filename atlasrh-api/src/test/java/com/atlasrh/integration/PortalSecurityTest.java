package com.atlasrh.integration;

import com.atlasrh.entity.enums.LeaveStatus;
import com.atlasrh.entity.*;
import com.atlasrh.security.JwtService;
import org.springframework.security.crypto.password.PasswordEncoder;
import tools.jackson.databind.ObjectMapper;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

import javax.crypto.SecretKey;
import java.time.LocalDate;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PortalSecurityTest {
    private static final String SECRET = java.util.UUID.randomUUID().toString();
    private static final SecretKey KEY = Keys.hmacShaKeyFor(SECRET.getBytes(StandardCharsets.UTF_8));

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("jwt.secret", () -> SECRET);
    }

    @Autowired JwtService jwtService;
    @Autowired ObjectMapper mapper;
    @Autowired PasswordEncoder encoder;
    @Autowired MockMvc mvc;
    @Autowired EntityManager em;
    long owner;
    long request;

    @BeforeEach
    void prepareLeave() {
        Department department = Department.builder().name("Testing").build();
        em.persist(department);
        Employee employee = Employee.builder().firstName("Sara").lastName("Test").position("Dev")
                .matricule("SEC1").email("sara@example.org").hireDate(LocalDate.now())
                .department(department).build();
        em.persist(employee);
        owner = employee.getId();
        LeaveType type = LeaveType.builder().name("Personal").defaultDaysPerYear(10).build();
        em.persist(type);
        LeaveRequest leave = LeaveRequest.builder().employee(employee).leaveType(type)
                .startDate(LocalDate.now()).endDate(LocalDate.now()).businessDaysCount(1).reason("Test").build();
        em.persist(leave);
        request = leave.getId();
        em.flush();
        em.clear();
    }

    String token(long id, String role) {
        return "Bearer " + Jwts.builder().subject("sara@example.org").claim("employeeId", id).claim("role", role)
                .expiration(new Date(System.currentTimeMillis() + 60000)).signWith(KEY).compact();
    }

    private ResultMatcher securityError(int code) {
        return result -> {
            status().is(code).match(result);
            content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON).match(result);
            jsonPath("$.status").value(code).match(result);
            jsonPath("$.timestamp").isString().match(result);
            jsonPath("$.message").isNotEmpty().match(result);
            jsonPath("$.passwordHash").doesNotHaveJsonPath().match(result);
            jsonPath("$.token").doesNotHaveJsonPath().match(result);
        };
    }

    void cancel(long pathId, String auth, int expected, LeaveStatus after) throws Exception {
        var call = patch("/api/employee/{id}/leave-requests/{request}/cancel", pathId, request);
        if (auth != null) call.header("Authorization", auth);
        var result = mvc.perform(call).andExpect(status().is(expected));
        if (expected == 401 || expected == 403) result.andExpect(securityError(expected));
        em.flush();
        em.clear();
        assertEquals(after, em.find(LeaveRequest.class, request).getStatus());
    }

    @Test void loginTokenAllowsCancellationOnlyOnAuthenticatedRequest() throws Exception {
        Employee employee = em.find(Employee.class, owner);
        String password = java.util.UUID.randomUUID().toString();
        employee.setPasswordHash(encoder.encode(password));
        em.flush();
        em.clear();
        var response = mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("""
                                {"email":"sara@example.org","password":"%s"}
                                """.formatted(password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("Bearer"))
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.passwordHash").doesNotHaveJsonPath())
                .andExpect(cookie().doesNotExist("JSESSIONID"));

        String token = mapper.readTree(response.andReturn().getResponse().getContentAsString()).get("token").asString();
        assertEquals(owner, jwtService.validateToken(token).employeeId());
        cancel(owner, "Bearer " + token, 200, LeaveStatus.ANNULEE);
        cancel(owner, null, 401, LeaveStatus.ANNULEE);
    }

    @Test void invalidIdentityClaimsAreRejected() throws Exception {
        cancel(owner, token(0, "EMPLOYE"), 401, LeaveStatus.EN_ATTENTE);
        cancel(owner, token(owner, "UNKNOWN"), 401, LeaveStatus.EN_ATTENTE);
    }

    @Test void swaggerDescribesBearerAuthenticationAndPublicLogin() throws Exception {
        mvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
        mvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.scheme").value("bearer"))
                .andExpect(jsonPath("$.components.securitySchemes.bearerAuth.bearerFormat").value("JWT"))
                .andExpect(jsonPath("$.security[0].bearerAuth").isArray())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post.security").isEmpty());
    }

    @Test void wrongPasswordDoesNotRevealCredentials() throws Exception {
        em.find(Employee.class, owner).setPasswordHash(encoder.encode(java.util.UUID.randomUUID().toString()));
        mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("""
                                {"email":"sara@example.org","password":"invalid"}
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.token").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.passwordHash").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());
    }

    @Test void ownerCancels() throws Exception {
        cancel(owner, token(owner, "EMPLOYE"), 200, LeaveStatus.ANNULEE);
    }

    @Test void otherEmployeeDenied() throws Exception {
        cancel(owner + 1, token(owner + 1, "EMPLOYE"), 403, LeaveStatus.EN_ATTENTE);
        cancel(owner, token(owner + 1, "EMPLOYE"), 403, LeaveStatus.EN_ATTENTE);
    }

    @Test void wrongRoleDenied() throws Exception {
        cancel(owner, token(owner, "RH"), 403, LeaveStatus.EN_ATTENTE);
    }

    @Test void authenticationRequired() throws Exception {
        cancel(owner, null, 401, LeaveStatus.EN_ATTENTE);
        cancel(owner, "Bearer invalid", 401, LeaveStatus.EN_ATTENTE);
    }

    @Test void approvedLeaveCannotBeCancelled() throws Exception {
        em.find(LeaveRequest.class, request).setStatus(LeaveStatus.APPROUVEE);
        cancel(owner, token(owner, "EMPLOYE"), 409, LeaveStatus.APPROUVEE);
    }

    @Test void invalidSignatureAndExpirationAreRejected() throws Exception {
        for (String jwt : new String[] {
                Jwts.builder().subject("sara@example.org").claim("employeeId", owner).claim("role", "EMPLOYE")
                        .expiration(new Date(System.currentTimeMillis() + 60000))
                        .signWith(Jwts.SIG.HS256.key().build()).compact(),
                Jwts.builder().subject("sara@example.org").claim("employeeId", owner).claim("role", "EMPLOYE")
                        .expiration(new Date(0)).signWith(KEY).compact(),
                Jwts.builder().subject("sara@example.org").claim("employeeId", owner).claim("role", "EMPLOYE")
                        .signWith(KEY).compact()}) {
            cancel(owner, "Bearer " + jwt, 401, LeaveStatus.EN_ATTENTE);
        }
    }

    @Test void loginIsPublicAndDoesNotCreateASession() throws Exception {
        mvc.perform(post("/api/auth/login").contentType("application/json")
                        .content("""
                                {"email":"unknown@example.org","password":"invalid"}
                                """))
                .andExpect(securityError(401))
                .andExpect(jsonPath("$.message").exists())
                .andExpect(cookie().doesNotExist("JSESSIONID"));
    }

    @Test void roleAndDefaultRules() throws Exception {
        mvc.perform(get("/api/departments").header("Authorization", token(owner, "RH")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/departments").header("Authorization", token(owner, "MANAGER")))
                .andExpect(securityError(403));
        mvc.perform(get("/api/manager/pending-requests").header("Authorization", token(owner, "MANAGER")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/employee/{id}/seniority", owner).header("Authorization", token(owner, "EMPLOYE")))
                .andExpect(status().isOk());
        mvc.perform(get("/api/unconfigured").header("Authorization", token(owner, "RH")))
                .andExpect(securityError(403));
        mvc.perform(get("/api/departments")).andExpect(securityError(401));
    }

    @Test void personalRequestsStayPrivate() throws Exception {
        String url = "/api/employee/{id}/leave-requests";
        String employee = token(owner, "EMPLOYE");
        mvc.perform(get(url, owner).header("Authorization", employee))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(request));
        mvc.perform(get(url, owner).param("status", "ANNULEE").header("Authorization", employee))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isEmpty());
        mvc.perform(get(url, owner + 1).header("Authorization", employee)).andExpect(securityError(403));
        mvc.perform(post(url, owner + 1).header("Authorization", employee)).andExpect(securityError(403));
    }

    @Test void hrCanReadEmployeesWithoutCredentials() throws Exception {
        String hr = token(owner, "RH");
        mvc.perform(get("/api/employees/{id}", owner).header("Authorization", hr))
                .andExpect(status().isOk()).andExpect(jsonPath("$.passwordHash").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath());
        mvc.perform(get("/api/employees").param("search", "Sara").header("Authorization", hr))
                .andExpect(status().isOk()).andExpect(jsonPath("$.content[0].id").value(owner));
        mvc.perform(get("/api/employees").header("Authorization", hr)).andExpect(status().isOk());
        mvc.perform(get("/api/employees/{id}", owner).header("Authorization", token(owner, "EMPLOYE")))
                .andExpect(securityError(403));
    }

    @Test void hrManagesContracts() throws Exception {
        String hr = token(owner, "RH");
        String body = """
                {"employeeId":%d,"type":"CDI","startDate":"2025-01-01","grossSalary":7000}
                """.formatted(owner);
        mvc.perform(post("/api/contracts").header("Authorization", hr).contentType("application/json").content(body))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/contracts/employee/{id}", owner).header("Authorization", hr))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].type").value("CDI"));
        Long id = em.createQuery("select c.id from Contract c where c.employee.id = :owner", Long.class)
                .setParameter("owner", owner).getSingleResult();
        mvc.perform(patch("/api/contracts/{id}/terminate", id).header("Authorization", token(owner, "MANAGER")))
                .andExpect(securityError(403));
        mvc.perform(patch("/api/contracts/{id}/terminate", id).header("Authorization", hr))
                .andExpect(status().isOk());
    }

    @Test void onlyHrCanChangeDepartments() throws Exception {
        Department department = Department.builder().name("Temporary").build();
        em.persist(department);
        String url = "/api/departments/{id}";
        String hr = token(owner, "RH");
        mvc.perform(delete(url, department.getId()).header("Authorization", token(owner, "MANAGER")))
                .andExpect(securityError(403));
        mvc.perform(put(url, department.getId()).header("Authorization", hr)
                        .contentType("application/json").content("{\"name\":\"Updated\"}"))
                .andExpect(status().isOk());
        mvc.perform(get(url, department.getId()).header("Authorization", hr))
                .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Updated"));
        mvc.perform(delete(url, department.getId()).header("Authorization", hr))
                .andExpect(status().isNoContent());
        mvc.perform(get(url, department.getId()).header("Authorization", hr))
                .andExpect(status().isNotFound());
    }
}

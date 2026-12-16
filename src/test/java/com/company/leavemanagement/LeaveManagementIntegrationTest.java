package com.company.leavemanagement;

import com.company.leavemanagement.dto.auth.AuthResponse;
import com.company.leavemanagement.dto.auth.LoginRequest;
import com.company.leavemanagement.dto.auth.RegisterRequest;
import com.company.leavemanagement.dto.leave.LeaveApplyRequest;
import com.company.leavemanagement.dto.leave.LeaveReviewRequest;
import com.company.leavemanagement.entity.Employee;
import com.company.leavemanagement.entity.LeaveType;
import com.company.leavemanagement.entity.Role;
import com.company.leavemanagement.repository.EmployeeRepository;
import com.company.leavemanagement.service.LeaveBalanceService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class LeaveManagementIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private EmployeeRepository employeeRepository;

    @Autowired
    private LeaveBalanceService leaveBalanceService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private String adminToken;

    @BeforeEach
    void setUpAdmin() throws Exception {
        Employee admin = employeeRepository.save(new Employee(
                "EMP-900",
                "System Admin",
                "sysadmin@company.com",
                passwordEncoder.encode("Admin@123"),
                "HR",
                Role.ADMIN
        ));
        leaveBalanceService.initializeYearlyBalances(admin, LocalDate.now().getYear());

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new LoginRequest("sysadmin@company.com", "Admin@123"))))
                .andExpect(status().isOk())
                .andReturn();

        AuthResponse auth = objectMapper.readValue(loginResult.getResponse().getContentAsString(), AuthResponse.class);
        adminToken = auth.token();
    }

    @Test
    void fullLeaveWorkflow_registerApplyApproveHistoryBalanceAndCancel() throws Exception {
        // 1. Unauthenticated access is rejected with 401
        mockMvc.perform(get("/api/leaves"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // 2. Employee registers via public auth endpoint
        RegisterRequest registerReq = new RegisterRequest(
                "EMP-101",
                "Jane Doe",
                "jane.doe@company.com",
                "Secret@123",
                "Engineering"
        );

        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.employee.role").value("EMPLOYEE"))
                .andReturn();

        AuthResponse employeeAuth = objectMapper.readValue(
                registerResult.getResponse().getContentAsString(), AuthResponse.class);
        String employeeToken = employeeAuth.token();

        // 3. Employee cannot access admin endpoints (403)
        mockMvc.perform(get("/api/admin/leaves")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        // Pick next Monday -> Wednesday (3 working days, guaranteed future & weekday)
        LocalDate nextMonday = nextWeekdayMonday(LocalDate.now().plusWeeks(1));
        LocalDate nextWednesday = nextMonday.plusDays(2);

        // 4. Employee submits valid leave request
        LeaveApplyRequest leaveReq = new LeaveApplyRequest(
                LeaveType.ANNUAL,
                nextMonday,
                nextWednesday,
                "Planned family vacation"
        );

        MvcResult applyResult = mockMvc.perform(post("/api/leaves")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(leaveReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.totalDays").value(3))
                .andReturn();

        JsonNode createdLeave = objectMapper.readTree(applyResult.getResponse().getContentAsString());
        long leaveId = createdLeave.get("id").asLong();

        // 5. Overlapping leave request fails with 409 Conflict
        mockMvc.perform(post("/api/leaves")
                        .header("Authorization", "Bearer " + employeeToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(leaveReq)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409));

        // 6. Employee views leave history filtered by PENDING
        mockMvc.perform(get("/api/leaves?status=PENDING")
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(leaveId));

        // 7. Admin views pending requests and approves
        mockMvc.perform(get("/api/admin/leaves?status=PENDING")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].employeeEmail").doesNotExist())
                .andExpect(jsonPath("$.content[0].employeeCode").value("EMP-101"));

        mockMvc.perform(patch("/api/admin/leaves/{id}/approve", leaveId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LeaveReviewRequest("Enjoy your vacation"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.reviewedByName").value("System Admin"));

        // 8. Verify annual leave balance deducted by 3 days (18 - 3 = 15)
        mockMvc.perform(get("/api/leaves/balances?year=" + nextMonday.getYear())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.leaveType=='ANNUAL')].usedDays").value(3))
                .andExpect(jsonPath("$[?(@.leaveType=='ANNUAL')].remainingDays").value(15));

        // 9. Employee cancels upcoming approved leave and balance is restored
        mockMvc.perform(patch("/api/leaves/{id}/cancel", leaveId)
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        mockMvc.perform(get("/api/leaves/balances?year=" + nextMonday.getYear())
                        .header("Authorization", "Bearer " + employeeToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.leaveType=='ANNUAL')].usedDays").value(0))
                .andExpect(jsonPath("$[?(@.leaveType=='ANNUAL')].remainingDays").value(18));
    }

    @Test
    void rejectionFlowAndValidationErrors_returnStructuredApiErrors() throws Exception {
        RegisterRequest registerReq = new RegisterRequest(
                "EMP-102",
                "Mark Lee",
                "mark.lee@company.com",
                "Secret@123",
                "Finance"
        );
        MvcResult registerResult = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(registerReq)))
                .andExpect(status().isCreated())
                .andReturn();
        String empToken = objectMapper.readValue(
                registerResult.getResponse().getContentAsString(), AuthResponse.class).token();

        // Bean validation failure: blank reason and null fields
        mockMvc.perform(post("/api/leaves")
                        .header("Authorization", "Bearer " + empToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"leaveType\":\"SICK\",\"reason\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.startDate").exists())
                .andExpect(jsonPath("$.fieldErrors.reason").exists());

        LocalDate nextMonday = nextWeekdayMonday(LocalDate.now().plusWeeks(2));
        LeaveApplyRequest leaveReq = new LeaveApplyRequest(
                LeaveType.SICK,
                nextMonday,
                nextMonday.plusDays(1),
                "Dental surgery recovery"
        );
        MvcResult created = mockMvc.perform(post("/api/leaves")
                        .header("Authorization", "Bearer " + empToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(leaveReq)))
                .andExpect(status().isCreated())
                .andReturn();
        long leaveId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Admin rejection without comment returns 400
        mockMvc.perform(patch("/api/admin/leaves/{id}/reject", leaveId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LeaveReviewRequest(""))))
                .andExpect(status().isBadRequest());

        // Admin rejection with comment succeeds
        MvcResult rejected = mockMvc.perform(patch("/api/admin/leaves/{id}/reject", leaveId)
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LeaveReviewRequest("Critical release window"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.reviewComment").value("Critical release window"))
                .andReturn();

        assertThat(rejected.getResponse().getStatus()).isEqualTo(200);
    }

    private LocalDate nextWeekdayMonday(LocalDate from) {
        LocalDate date = from;
        while (date.getDayOfWeek() != DayOfWeek.MONDAY) {
            date = date.plusDays(1);
        }
        return date;
    }
}


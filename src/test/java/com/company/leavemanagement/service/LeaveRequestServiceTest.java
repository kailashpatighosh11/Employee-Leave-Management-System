package com.company.leavemanagement.service;

import com.company.leavemanagement.config.LeavePolicyProperties;
import com.company.leavemanagement.dto.leave.LeaveApplyRequest;
import com.company.leavemanagement.dto.leave.LeaveRequestResponse;
import com.company.leavemanagement.dto.leave.LeaveReviewRequest;
import com.company.leavemanagement.entity.Employee;
import com.company.leavemanagement.entity.LeaveBalance;
import com.company.leavemanagement.entity.LeaveRequest;
import com.company.leavemanagement.entity.LeaveStatus;
import com.company.leavemanagement.entity.LeaveType;
import com.company.leavemanagement.entity.Role;
import com.company.leavemanagement.exception.InsufficientLeaveBalanceException;
import com.company.leavemanagement.exception.InvalidLeaveRequestException;
import com.company.leavemanagement.exception.LeaveConflictException;
import com.company.leavemanagement.exception.UnauthorizedActionException;
import com.company.leavemanagement.repository.LeaveRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveRequestServiceTest {

    @Mock
    private LeaveRequestRepository leaveRequestRepository;

    @Mock
    private EmployeeService employeeService;

    @Mock
    private LeaveBalanceService leaveBalanceService;

    private LeaveRequestService leaveRequestService;
    private Employee employee;
    private Employee admin;

    // Fixed clock on Monday, 2026-06-01
    private final Clock fixedClock = Clock.fixed(Instant.parse("2026-06-01T09:00:00Z"), ZoneOffset.UTC);

    @BeforeEach
    void setUp() {
        LeavePolicyProperties policy = new LeavePolicyProperties(30, 18, 10, 7);
        leaveRequestService = new LeaveRequestService(
                leaveRequestRepository,
                employeeService,
                leaveBalanceService,
                policy,
                fixedClock
        );

        employee = new Employee("EMP-002", "Alice Johnson", "alice@company.com", "hashed", "Engineering", Role.EMPLOYEE);
        ReflectionTestUtils.setField(employee, "id", 2L);

        admin = new Employee("EMP-001", "HR Admin", "admin@company.com", "hashed", "HR", Role.ADMIN);
        ReflectionTestUtils.setField(admin, "id", 1L);
    }

    @Test
    void calculateWorkingDays_excludesWeekends() {
        // Mon 2026-06-08 to Sun 2026-06-14 => 5 working days
        int days = leaveRequestService.calculateWorkingDays(
                LocalDate.of(2026, 6, 8),
                LocalDate.of(2026, 6, 14)
        );
        assertThat(days).isEqualTo(5);
    }

    @Test
    void submitLeaveRequest_rejectsPastStartDate() {
        when(employeeService.findEntityById(2L)).thenReturn(employee);

        LeaveApplyRequest request = new LeaveApplyRequest(
                LeaveType.ANNUAL,
                LocalDate.of(2026, 5, 29),
                LocalDate.of(2026, 6, 2),
                "Family trip"
        );

        assertThatThrownBy(() -> leaveRequestService.submitLeaveRequest(2L, request))
                .isInstanceOf(InvalidLeaveRequestException.class)
                .hasMessageContaining("past");
    }

    @Test
    void submitLeaveRequest_rejectsEndDateBeforeStartDate() {
        when(employeeService.findEntityById(2L)).thenReturn(employee);

        LeaveApplyRequest request = new LeaveApplyRequest(
                LeaveType.CASUAL,
                LocalDate.of(2026, 6, 10),
                LocalDate.of(2026, 6, 8),
                "Personal errand"
        );

        assertThatThrownBy(() -> leaveRequestService.submitLeaveRequest(2L, request))
                .isInstanceOf(InvalidLeaveRequestException.class)
                .hasMessageContaining("earlier than start date");
    }

    @Test
    void submitLeaveRequest_rejectsWeekendOnlyRange() {
        when(employeeService.findEntityById(2L)).thenReturn(employee);

        LeaveApplyRequest request = new LeaveApplyRequest(
                LeaveType.ANNUAL,
                LocalDate.of(2026, 6, 6), // Saturday
                LocalDate.of(2026, 6, 7), // Sunday
                "Weekend off"
        );

        assertThatThrownBy(() -> leaveRequestService.submitLeaveRequest(2L, request))
                .isInstanceOf(InvalidLeaveRequestException.class)
                .hasMessageContaining("no working days");
    }

    @Test
    void submitLeaveRequest_rejectsCrossYearRange() {
        when(employeeService.findEntityById(2L)).thenReturn(employee);

        LeaveApplyRequest request = new LeaveApplyRequest(
                LeaveType.ANNUAL,
                LocalDate.of(2026, 12, 28),
                LocalDate.of(2027, 1, 4),
                "Year end vacation"
        );

        assertThatThrownBy(() -> leaveRequestService.submitLeaveRequest(2L, request))
                .isInstanceOf(InvalidLeaveRequestException.class)
                .hasMessageContaining("calendar years");
    }

    @Test
    void submitLeaveRequest_rejectsOverlappingDates() {
        when(employeeService.findEntityById(2L)).thenReturn(employee);
        when(leaveRequestRepository.existsOverlappingLeave(eq(2L), any(), any(), any())).thenReturn(true);

        LeaveApplyRequest request = new LeaveApplyRequest(
                LeaveType.ANNUAL,
                LocalDate.of(2026, 6, 8),
                LocalDate.of(2026, 6, 10),
                "Annual vacation"
        );

        assertThatThrownBy(() -> leaveRequestService.submitLeaveRequest(2L, request))
                .isInstanceOf(LeaveConflictException.class)
                .hasMessageContaining("overlapping");
    }

    @Test
    void submitLeaveRequest_rejectsInsufficientBalance() {
        when(employeeService.findEntityById(2L)).thenReturn(employee);
        when(leaveRequestRepository.existsOverlappingLeave(eq(2L), any(), any(), any())).thenReturn(false);

        LeaveBalance exhausted = new LeaveBalance(employee, LeaveType.CASUAL, 2026, 7);
        exhausted.setUsedDays(6); // only 1 day remaining
        when(leaveBalanceService.getOrCreateBalance(employee, LeaveType.CASUAL, 2026)).thenReturn(exhausted);

        LeaveApplyRequest request = new LeaveApplyRequest(
                LeaveType.CASUAL,
                LocalDate.of(2026, 6, 8), // Mon
                LocalDate.of(2026, 6, 10), // Wed -> 3 working days
                "Personal break"
        );

        assertThatThrownBy(() -> leaveRequestService.submitLeaveRequest(2L, request))
                .isInstanceOf(InsufficientLeaveBalanceException.class)
                .hasMessageContaining("Insufficient CASUAL leave balance");
    }

    @Test
    void approveLeave_preventsSelfApproval() {
        LeaveRequest ownLeave = new LeaveRequest(
                admin, LeaveType.ANNUAL, LocalDate.of(2026, 6, 8), LocalDate.of(2026, 6, 9), 2, "Rest"
        );
        ReflectionTestUtils.setField(ownLeave, "id", 10L);
        when(leaveRequestRepository.findWithDetailsById(10L)).thenReturn(Optional.of(ownLeave));

        assertThatThrownBy(() -> leaveRequestService.approveLeave(1L, 10L, new LeaveReviewRequest("Self ok")))
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("own leave");
    }

    @Test
    void rejectLeave_requiresComment() {
        assertThatThrownBy(() -> leaveRequestService.rejectLeave(1L, 10L, new LeaveReviewRequest("   ")))
                .isInstanceOf(InvalidLeaveRequestException.class)
                .hasMessageContaining("comment is required");
    }

    @Test
    void approveAndCancelUpcomingLeave_updatesStatusAndRestoresBalance() {
        LeaveRequest pending = new LeaveRequest(
                employee, LeaveType.ANNUAL, LocalDate.of(2026, 6, 15), LocalDate.of(2026, 6, 17), 3, "Summer trip"
        );
        ReflectionTestUtils.setField(pending, "id", 20L);

        when(leaveRequestRepository.findWithDetailsById(20L)).thenReturn(Optional.of(pending));
        when(employeeService.findEntityById(1L)).thenReturn(admin);
        when(leaveRequestRepository.save(any(LeaveRequest.class))).thenAnswer(inv -> inv.getArgument(0));

        LeaveRequestResponse approved = leaveRequestService.approveLeave(1L, 20L, new LeaveReviewRequest("Approved"));
        assertThat(approved.status()).isEqualTo(LeaveStatus.APPROVED);
        verify(leaveBalanceService).deductBalance(employee, LeaveType.ANNUAL, 2026, 3);

        LeaveRequestResponse cancelled = leaveRequestService.cancelMyLeave(2L, 20L);
        assertThat(cancelled.status()).isEqualTo(LeaveStatus.CANCELLED);
        verify(leaveBalanceService).restoreBalance(employee, LeaveType.ANNUAL, 2026, 3);
    }
}


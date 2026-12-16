package com.company.leavemanagement.controller;

import com.company.leavemanagement.dto.employee.CreateEmployeeRequest;
import com.company.leavemanagement.dto.employee.EmployeeResponse;
import com.company.leavemanagement.dto.employee.LeaveBalanceResponse;
import com.company.leavemanagement.dto.employee.UpdateEmployeeRoleRequest;
import com.company.leavemanagement.dto.employee.UpdateEmployeeStatusRequest;
import com.company.leavemanagement.dto.leave.LeaveRequestResponse;
import com.company.leavemanagement.dto.leave.LeaveReviewRequest;
import com.company.leavemanagement.dto.leave.PagedResponse;
import com.company.leavemanagement.entity.LeaveStatus;
import com.company.leavemanagement.entity.LeaveType;
import com.company.leavemanagement.security.AuthenticatedUser;
import com.company.leavemanagement.service.EmployeeService;
import com.company.leavemanagement.service.LeaveBalanceService;
import com.company.leavemanagement.service.LeaveRequestService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminLeaveController {

    private final LeaveRequestService leaveRequestService;
    private final EmployeeService employeeService;
    private final LeaveBalanceService leaveBalanceService;
    private final Clock clock;

    public AdminLeaveController(
            LeaveRequestService leaveRequestService,
            EmployeeService employeeService,
            LeaveBalanceService leaveBalanceService,
            Clock clock
    ) {
        this.leaveRequestService = leaveRequestService;
        this.employeeService = employeeService;
        this.leaveBalanceService = leaveBalanceService;
        this.clock = clock;
    }

    @GetMapping("/leaves")
    public ResponseEntity<PagedResponse<LeaveRequestResponse>> getAllLeaveRequests(
            @RequestParam(required = false) Long employeeId,
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(required = false) LeaveType leaveType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction
    ) {
        Pageable pageable = PaginationUtils.buildPageable(page, size, sortBy, direction);
        return ResponseEntity.ok(
                leaveRequestService.getAllLeavesForAdmin(employeeId, status, leaveType, pageable)
        );
    }

    @GetMapping("/leaves/{id}")
    public ResponseEntity<LeaveRequestResponse> getLeaveRequestById(@PathVariable Long id) {
        return ResponseEntity.ok(leaveRequestService.getLeaveByIdForAdmin(id));
    }

    @PatchMapping("/leaves/{id}/approve")
    public ResponseEntity<LeaveRequestResponse> approveLeave(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) LeaveReviewRequest reviewRequest
    ) {
        return ResponseEntity.ok(leaveRequestService.approveLeave(admin.getId(), id, reviewRequest));
    }

    @PatchMapping("/leaves/{id}/reject")
    public ResponseEntity<LeaveRequestResponse> rejectLeave(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody LeaveReviewRequest reviewRequest
    ) {
        return ResponseEntity.ok(leaveRequestService.rejectLeave(admin.getId(), id, reviewRequest));
    }

    @GetMapping("/employees")
    public ResponseEntity<PagedResponse<EmployeeResponse>> getAllEmployees(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "id") String sortBy,
            @RequestParam(defaultValue = "ASC") Sort.Direction direction
    ) {
        Pageable pageable = PaginationUtils.buildPageable(page, size, sortBy, direction);
        return ResponseEntity.ok(employeeService.getAllEmployees(pageable));
    }

    @GetMapping("/employees/{id}")
    public ResponseEntity<EmployeeResponse> getEmployeeById(@PathVariable Long id) {
        return ResponseEntity.ok(employeeService.getEmployeeById(id));
    }

    @PostMapping("/employees")
    public ResponseEntity<EmployeeResponse> createEmployee(@Valid @RequestBody CreateEmployeeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(employeeService.createEmployeeByAdmin(request));
    }

    @PatchMapping("/employees/{id}/status")
    public ResponseEntity<EmployeeResponse> updateEmployeeStatus(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody UpdateEmployeeStatusRequest request
    ) {
        return ResponseEntity.ok(employeeService.updateEmployeeStatus(id, request.active(), admin.getId()));
    }

    @PatchMapping("/employees/{id}/role")
    public ResponseEntity<EmployeeResponse> updateEmployeeRole(
            @AuthenticationPrincipal AuthenticatedUser admin,
            @PathVariable Long id,
            @Valid @RequestBody UpdateEmployeeRoleRequest request
    ) {
        return ResponseEntity.ok(employeeService.updateEmployeeRole(id, request.role(), admin.getId()));
    }

    @GetMapping("/employees/{id}/balances")
    public ResponseEntity<List<LeaveBalanceResponse>> getEmployeeBalances(
            @PathVariable Long id,
            @RequestParam(required = false) Integer year
    ) {
        int targetYear = year != null ? year : LocalDate.now(clock).getYear();
        return ResponseEntity.ok(leaveBalanceService.getEmployeeBalances(id, targetYear));
    }
}


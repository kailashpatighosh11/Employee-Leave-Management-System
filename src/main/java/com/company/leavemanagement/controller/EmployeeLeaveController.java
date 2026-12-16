package com.company.leavemanagement.controller;

import com.company.leavemanagement.dto.employee.LeaveBalanceResponse;
import com.company.leavemanagement.dto.leave.LeaveApplyRequest;
import com.company.leavemanagement.dto.leave.LeaveRequestResponse;
import com.company.leavemanagement.dto.leave.PagedResponse;
import com.company.leavemanagement.entity.LeaveStatus;
import com.company.leavemanagement.entity.LeaveType;
import com.company.leavemanagement.security.AuthenticatedUser;
import com.company.leavemanagement.service.LeaveBalanceService;
import com.company.leavemanagement.service.LeaveRequestService;
import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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
@RequestMapping("/api/leaves")
public class EmployeeLeaveController {

    private final LeaveRequestService leaveRequestService;
    private final LeaveBalanceService leaveBalanceService;
    private final Clock clock;

    public EmployeeLeaveController(
            LeaveRequestService leaveRequestService,
            LeaveBalanceService leaveBalanceService,
            Clock clock
    ) {
        this.leaveRequestService = leaveRequestService;
        this.leaveBalanceService = leaveBalanceService;
        this.clock = clock;
    }

    @PostMapping
    public ResponseEntity<LeaveRequestResponse> applyLeave(
            @AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody LeaveApplyRequest request
    ) {
        LeaveRequestResponse created = leaveRequestService.submitLeaveRequest(user.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<PagedResponse<LeaveRequestResponse>> getMyLeaveHistory(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) LeaveStatus status,
            @RequestParam(required = false) LeaveType leaveType,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "DESC") Sort.Direction direction
    ) {
        Pageable pageable = PaginationUtils.buildPageable(page, size, sortBy, direction);
        return ResponseEntity.ok(leaveRequestService.getMyLeaveHistory(user.getId(), status, leaveType, pageable));
    }

    @GetMapping("/{id}")
    public ResponseEntity<LeaveRequestResponse> getMyLeaveById(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(leaveRequestService.getMyLeaveById(user.getId(), id));
    }

    @PatchMapping("/{id}/cancel")
    public ResponseEntity<LeaveRequestResponse> cancelMyLeave(
            @AuthenticationPrincipal AuthenticatedUser user,
            @PathVariable Long id
    ) {
        return ResponseEntity.ok(leaveRequestService.cancelMyLeave(user.getId(), id));
    }

    @GetMapping("/balances")
    public ResponseEntity<List<LeaveBalanceResponse>> getMyBalances(
            @AuthenticationPrincipal AuthenticatedUser user,
            @RequestParam(required = false) Integer year
    ) {
        int targetYear = year != null ? year : LocalDate.now(clock).getYear();
        return ResponseEntity.ok(leaveBalanceService.getEmployeeBalances(user.getId(), targetYear));
    }
}


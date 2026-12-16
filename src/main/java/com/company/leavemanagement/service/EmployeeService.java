package com.company.leavemanagement.service;

import com.company.leavemanagement.dto.auth.RegisterRequest;
import com.company.leavemanagement.dto.employee.CreateEmployeeRequest;
import com.company.leavemanagement.dto.employee.EmployeeResponse;
import com.company.leavemanagement.dto.leave.PagedResponse;
import com.company.leavemanagement.entity.Employee;
import com.company.leavemanagement.entity.Role;
import com.company.leavemanagement.exception.DuplicateResourceException;
import com.company.leavemanagement.exception.InvalidLeaveRequestException;
import com.company.leavemanagement.exception.ResourceNotFoundException;
import com.company.leavemanagement.repository.EmployeeRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

@Service
public class EmployeeService {

    private final EmployeeRepository employeeRepository;
    private final LeaveBalanceService leaveBalanceService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public EmployeeService(
            EmployeeRepository employeeRepository,
            LeaveBalanceService leaveBalanceService,
            PasswordEncoder passwordEncoder,
            Clock clock
    ) {
        this.employeeRepository = employeeRepository;
        this.leaveBalanceService = leaveBalanceService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    public Employee registerEmployee(RegisterRequest request) {
        return createEmployeeInternal(
                request.employeeCode(),
                request.fullName(),
                request.email(),
                request.password(),
                request.department(),
                Role.EMPLOYEE
        );
    }

    @Transactional
    public EmployeeResponse createEmployeeByAdmin(CreateEmployeeRequest request) {
        Employee saved = createEmployeeInternal(
                request.employeeCode(),
                request.fullName(),
                request.email(),
                request.password(),
                request.department(),
                request.role()
        );
        return EmployeeResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public Employee findEntityById(Long id) {
        return employeeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + id));
    }

    @Transactional(readOnly = true)
    public EmployeeResponse getEmployeeById(Long id) {
        return EmployeeResponse.from(findEntityById(id));
    }

    @Transactional(readOnly = true)
    public PagedResponse<EmployeeResponse> getAllEmployees(Pageable pageable) {
        Page<EmployeeResponse> page = employeeRepository.findAll(pageable).map(EmployeeResponse::from);
        return PagedResponse.from(page);
    }

    @Transactional
    public EmployeeResponse updateEmployeeStatus(Long id, boolean active, Long actingAdminId) {
        if (id.equals(actingAdminId) && !active) {
            throw new InvalidLeaveRequestException("Admins cannot deactivate their own account");
        }
        Employee employee = findEntityById(id);
        employee.setActive(active);
        return EmployeeResponse.from(employeeRepository.save(employee));
    }

    @Transactional
    public EmployeeResponse updateEmployeeRole(Long id, Role role, Long actingAdminId) {
        if (id.equals(actingAdminId) && role != Role.ADMIN) {
            throw new InvalidLeaveRequestException("Admins cannot demote their own role");
        }
        Employee employee = findEntityById(id);
        employee.setRole(role);
        return EmployeeResponse.from(employeeRepository.save(employee));
    }

    private Employee createEmployeeInternal(
            String employeeCode,
            String fullName,
            String email,
            String rawPassword,
            String department,
            Role role
    ) {
        String normalizedEmail = email.trim().toLowerCase();
        String normalizedCode = employeeCode.trim().toUpperCase();

        if (employeeRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new DuplicateResourceException("An employee with email '" + normalizedEmail + "' already exists");
        }
        if (employeeRepository.existsByEmployeeCodeIgnoreCase(normalizedCode)) {
            throw new DuplicateResourceException("An employee with code '" + normalizedCode + "' already exists");
        }

        Employee employee = new Employee(
                normalizedCode,
                fullName.trim(),
                normalizedEmail,
                passwordEncoder.encode(rawPassword),
                department.trim(),
                role
        );
        Employee saved = employeeRepository.save(employee);
        leaveBalanceService.initializeYearlyBalances(saved, LocalDate.now(clock).getYear());
        return saved;
    }
}


package com.company.leavemanagement.service;

import com.company.leavemanagement.dto.auth.AuthResponse;
import com.company.leavemanagement.dto.auth.LoginRequest;
import com.company.leavemanagement.dto.auth.RegisterRequest;
import com.company.leavemanagement.dto.employee.EmployeeResponse;
import com.company.leavemanagement.entity.Employee;
import com.company.leavemanagement.repository.EmployeeRepository;
import com.company.leavemanagement.security.AuthenticatedUser;
import com.company.leavemanagement.security.JwtService;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final EmployeeService employeeService;
    private final EmployeeRepository employeeRepository;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
            EmployeeService employeeService,
            EmployeeRepository employeeRepository,
            AuthenticationManager authenticationManager,
            JwtService jwtService
    ) {
        this.employeeService = employeeService;
        this.employeeRepository = employeeRepository;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        Employee employee = employeeService.registerEmployee(request);
        AuthenticatedUser principal = new AuthenticatedUser(employee);
        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, jwtService.getExpirationMs(), EmployeeResponse.from(employee));
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.email().trim().toLowerCase(), request.password())
        );

        AuthenticatedUser principal = (AuthenticatedUser) authentication.getPrincipal();
        Employee employee = employeeRepository.findById(principal.getId())
                .orElseThrow();
        String token = jwtService.generateToken(principal);
        return new AuthResponse(token, jwtService.getExpirationMs(), EmployeeResponse.from(employee));
    }
}


package com.company.leavemanagement.dto.auth;

import com.company.leavemanagement.dto.employee.EmployeeResponse;

public record AuthResponse(
        String token,
        String tokenType,
        long expiresInMs,
        EmployeeResponse employee
) {
    public AuthResponse(String token, long expiresInMs, EmployeeResponse employee) {
        this(token, "Bearer", expiresInMs, employee);
    }
}


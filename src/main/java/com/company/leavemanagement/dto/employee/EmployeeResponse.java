package com.company.leavemanagement.dto.employee;

import com.company.leavemanagement.entity.Employee;
import com.company.leavemanagement.entity.Role;

import java.time.LocalDateTime;

public record EmployeeResponse(
        Long id,
        String employeeCode,
        String fullName,
        String email,
        String department,
        Role role,
        boolean active,
        LocalDateTime createdAt
) {
    public static EmployeeResponse from(Employee employee) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getEmployeeCode(),
                employee.getFullName(),
                employee.getEmail(),
                employee.getDepartment(),
                employee.getRole(),
                employee.isActive(),
                employee.getCreatedAt()
        );
    }
}


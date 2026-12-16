package com.company.leavemanagement.service;

import com.company.leavemanagement.config.LeavePolicyProperties;
import com.company.leavemanagement.dto.employee.LeaveBalanceResponse;
import com.company.leavemanagement.entity.Employee;
import com.company.leavemanagement.entity.LeaveBalance;
import com.company.leavemanagement.entity.LeaveType;
import com.company.leavemanagement.exception.InsufficientLeaveBalanceException;
import com.company.leavemanagement.exception.ResourceNotFoundException;
import com.company.leavemanagement.repository.EmployeeRepository;
import com.company.leavemanagement.repository.LeaveBalanceRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LeaveBalanceService {

    private final LeaveBalanceRepository leaveBalanceRepository;
    private final EmployeeRepository employeeRepository;
    private final LeavePolicyProperties leavePolicyProperties;

    public LeaveBalanceService(
            LeaveBalanceRepository leaveBalanceRepository,
            EmployeeRepository employeeRepository,
            LeavePolicyProperties leavePolicyProperties
    ) {
        this.leaveBalanceRepository = leaveBalanceRepository;
        this.employeeRepository = employeeRepository;
        this.leavePolicyProperties = leavePolicyProperties;
    }

    @Transactional
    public void initializeYearlyBalances(Employee employee, int year) {
        for (LeaveType type : LeaveType.values()) {
            if (!type.isBalanceTracked()) {
                continue;
            }
            leaveBalanceRepository.findByEmployeeIdAndLeaveTypeAndLeaveYear(employee.getId(), type, year)
                    .orElseGet(() -> leaveBalanceRepository.save(
                            new LeaveBalance(employee, type, year, leavePolicyProperties.defaultAllocationFor(type))
                    ));
        }
    }

    @Transactional
    public LeaveBalance getOrCreateBalance(Employee employee, LeaveType leaveType, int year) {
        return leaveBalanceRepository.findByEmployeeIdAndLeaveTypeAndLeaveYear(employee.getId(), leaveType, year)
                .orElseGet(() -> leaveBalanceRepository.save(
                        new LeaveBalance(employee, leaveType, year, leavePolicyProperties.defaultAllocationFor(leaveType))
                ));
    }

    @Transactional
    public List<LeaveBalanceResponse> getEmployeeBalances(Long employeeId, int year) {
        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new ResourceNotFoundException("Employee not found with id: " + employeeId));

        initializeYearlyBalances(employee, year);

        return leaveBalanceRepository.findByEmployeeIdAndLeaveYearOrderByLeaveTypeAsc(employeeId, year)
                .stream()
                .map(LeaveBalanceResponse::from)
                .toList();
    }

    @Transactional
    public void deductBalance(Employee employee, LeaveType leaveType, int year, int days) {
        if (!leaveType.isBalanceTracked()) {
            return;
        }
        LeaveBalance balance = getOrCreateBalance(employee, leaveType, year);
        if (balance.getRemainingDays() < days) {
            throw new InsufficientLeaveBalanceException(
                    String.format("Insufficient %s leave balance for %d. Available: %d day(s), Requested: %d day(s)",
                            leaveType, year, balance.getRemainingDays(), days)
            );
        }
        balance.deductDays(days);
        leaveBalanceRepository.save(balance);
    }

    @Transactional
    public void restoreBalance(Employee employee, LeaveType leaveType, int year, int days) {
        if (!leaveType.isBalanceTracked()) {
            return;
        }
        LeaveBalance balance = getOrCreateBalance(employee, leaveType, year);
        balance.restoreDays(days);
        leaveBalanceRepository.save(balance);
    }
}


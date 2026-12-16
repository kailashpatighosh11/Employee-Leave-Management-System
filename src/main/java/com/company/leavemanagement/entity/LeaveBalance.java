package com.company.leavemanagement.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

@Entity
@Table(
        name = "leave_balances",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_balance_emp_type_year",
                        columnNames = {"employee_id", "leave_type", "leave_year"}
                )
        }
)
public class LeaveBalance extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "employee_id", nullable = false)
    private Employee employee;

    @Enumerated(EnumType.STRING)
    @Column(name = "leave_type", nullable = false, length = 20)
    private LeaveType leaveType;

    @Column(name = "leave_year", nullable = false)
    private int leaveYear;

    @Column(name = "total_allocated", nullable = false)
    private int totalAllocated;

    @Column(name = "used_days", nullable = false)
    private int usedDays = 0;

    @Version
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    public LeaveBalance() {
    }

    public LeaveBalance(Employee employee, LeaveType leaveType, int leaveYear, int totalAllocated) {
        this.employee = employee;
        this.leaveType = leaveType;
        this.leaveYear = leaveYear;
        this.totalAllocated = totalAllocated;
        this.usedDays = 0;
    }

    public int getRemainingDays() {
        return Math.max(0, totalAllocated - usedDays);
    }

    public void deductDays(int days) {
        if (days <= 0) {
            throw new IllegalArgumentException("Days to deduct must be positive");
        }
        if (days > getRemainingDays()) {
            throw new IllegalStateException("Insufficient leave balance for deduction");
        }
        this.usedDays += days;
    }

    public void restoreDays(int days) {
        if (days <= 0) {
            throw new IllegalArgumentException("Days to restore must be positive");
        }
        this.usedDays = Math.max(0, this.usedDays - days);
    }

    public Long getId() {
        return id;
    }

    public Employee getEmployee() {
        return employee;
    }

    public void setEmployee(Employee employee) {
        this.employee = employee;
    }

    public LeaveType getLeaveType() {
        return leaveType;
    }

    public void setLeaveType(LeaveType leaveType) {
        this.leaveType = leaveType;
    }

    public int getLeaveYear() {
        return leaveYear;
    }

    public void setLeaveYear(int leaveYear) {
        this.leaveYear = leaveYear;
    }

    public int getTotalAllocated() {
        return totalAllocated;
    }

    public void setTotalAllocated(int totalAllocated) {
        this.totalAllocated = totalAllocated;
    }

    public int getUsedDays() {
        return usedDays;
    }

    public void setUsedDays(int usedDays) {
        this.usedDays = usedDays;
    }
}


package com.company.leavemanagement.repository;

import com.company.leavemanagement.entity.LeaveBalance;
import com.company.leavemanagement.entity.LeaveType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface LeaveBalanceRepository extends JpaRepository<LeaveBalance, Long> {

    Optional<LeaveBalance> findByEmployeeIdAndLeaveTypeAndLeaveYear(Long employeeId, LeaveType leaveType, int leaveYear);

    List<LeaveBalance> findByEmployeeIdAndLeaveYearOrderByLeaveTypeAsc(Long employeeId, int leaveYear);
}


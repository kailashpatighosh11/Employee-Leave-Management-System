package com.company.leavemanagement.config;

import com.company.leavemanagement.entity.Employee;
import com.company.leavemanagement.entity.Role;
import com.company.leavemanagement.repository.EmployeeRepository;
import com.company.leavemanagement.service.LeaveBalanceService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    private final EmployeeRepository employeeRepository;
    private final LeaveBalanceService leaveBalanceService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public DataInitializer(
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

    @Override
    @Transactional
    public void run(String... args) {
        if (employeeRepository.count() > 0) {
            return;
        }

        int currentYear = LocalDate.now(clock).getYear();

        List<Employee> seedUsers = List.of(
                new Employee("EMP-001", "HR Admin", "admin@company.com",
                        passwordEncoder.encode("Admin@123"), "Human Resources", Role.ADMIN),
                new Employee("EMP-002", "Alice Johnson", "alice@company.com",
                        passwordEncoder.encode("Employee@123"), "Engineering", Role.EMPLOYEE),
                new Employee("EMP-003", "Bob Smith", "bob@company.com",
                        passwordEncoder.encode("Employee@123"), "Finance", Role.EMPLOYEE)
        );

        List<Employee> saved = employeeRepository.saveAll(seedUsers);
        saved.forEach(emp -> leaveBalanceService.initializeYearlyBalances(emp, currentYear));

        log.info("Seeded {} initial users (admin@company.com, alice@company.com, bob@company.com)", saved.size());
    }
}


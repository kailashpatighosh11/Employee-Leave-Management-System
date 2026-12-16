-- Reference MySQL 8.0 Schema for Employee Leave Management System
-- Hibernate JPA (`ddl-auto: update`) can manage these tables automatically,
-- or you can run this script directly against MySQL.

CREATE DATABASE IF NOT EXISTS leave_management_db
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE leave_management_db;

CREATE TABLE IF NOT EXISTS employees (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_code VARCHAR(30) NOT NULL UNIQUE,
    full_name VARCHAR(100) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    department VARCHAR(80) NOT NULL,
    role VARCHAR(20) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    INDEX idx_employees_email (email),
    INDEX idx_employees_department (department)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS leave_balances (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    leave_type VARCHAR(20) NOT NULL,
    leave_year INT NOT NULL,
    total_allocated INT NOT NULL,
    used_days INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT uk_balance_emp_type_year UNIQUE (employee_id, leave_type, leave_year),
    CONSTRAINT fk_balance_employee FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS leave_requests (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    employee_id BIGINT NOT NULL,
    leave_type VARCHAR(20) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    total_days INT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    reviewed_by_id BIGINT NULL,
    review_comment VARCHAR(500) NULL,
    reviewed_at DATETIME(6) NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL,
    updated_at DATETIME(6) NOT NULL,
    CONSTRAINT fk_leave_employee FOREIGN KEY (employee_id) REFERENCES employees (id) ON DELETE CASCADE,
    CONSTRAINT fk_leave_reviewer FOREIGN KEY (reviewed_by_id) REFERENCES employees (id) ON DELETE SET NULL,
    INDEX idx_leave_employee_status (employee_id, status),
    INDEX idx_leave_status_created (status, created_at)
) ENGINE=InnoDB;


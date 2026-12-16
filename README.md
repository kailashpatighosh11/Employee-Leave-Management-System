# Employee Leave Management System API

A structured RESTful backend API built with **Java 21**, **Spring Boot 3.5**, **Spring Security (JWT)**, **Spring Data JPA**, and **MySQL 8.0**.

## 1. Architecture & Layering

The application follows a clean, layered backend architecture:

```
HTTP Request
   │
   ▼
[ Security Filter Chain ]  ── JwtAuthenticationFilter + Role-Based Access Control (EMPLOYEE / ADMIN)
   │
   ▼
[ Controller Layer ]       ── AuthController, EmployeeLeaveController, AdminLeaveController
   │                          (DTO validation via @Valid, HTTP status mapping, pagination)
   ▼
[ Service Layer ]          ── AuthService, EmployeeService, LeaveBalanceService, LeaveRequestService
   │                          (Business rules, date/overlap/balance validation, @Transactional)
   ▼
[ Repository Layer ]       ── EmployeeRepository, LeaveBalanceRepository, LeaveRequestRepository
   │                          (Spring Data JPA, custom JPQL overlap query, Specifications)
   ▼
[ Entity / DB Layer ]      ── Employee, LeaveBalance, LeaveRequest ──► MySQL 8.0
```

- **Global Exception Handling**: `GlobalExceptionHandler` (`@RestControllerAdvice`) translates validation errors, domain rule violations, auth failures, and optimistic locking conflicts into a consistent `ApiError` JSON structure.
- **DTO Separation**: Immutable Java `record`s are used for all request and response payloads so JPA entities and sensitive fields (such as BCrypt password hashes) are never exposed.

---

## 2. Features & Business Rules

### Role-Based Workflows
- **Employee (`ROLE_EMPLOYEE`)**:
  - Register/login and retrieve profile
  - Submit leave requests (`ANNUAL`, `SICK`, `CASUAL`, `UNPAID`)
  - View personal leave history with filtering (`status`, `leaveType`) and pagination
  - View yearly leave balance allocations and remaining days
  - Cancel `PENDING` requests or upcoming `APPROVED` requests (automatically restoring deducted leave days)
- **Admin (`ROLE_ADMIN`)**:
  - View and filter all employee leave requests across the organization
  - Approve `PENDING` requests (atomically deducts leave balance inside a transaction)
  - Reject `PENDING` requests (requires a mandatory review comment)
  - Create employees, update roles/active status, and inspect any employee's leave balances

### Validation & Leave Rules
1. **Payload Validation**: Jakarta Bean Validation (`@NotNull`, `@NotBlank`, `@Email`, `@Size`, `@Pattern`) on request DTOs.
2. **Date Validation**:
   - `startDate` cannot be in the past.
   - `endDate` cannot be earlier than `startDate`.
   - Leave requests cannot span across calendar years.
   - Working days calculation excludes Saturdays and Sundays; weekend-only ranges are rejected.
   - Maximum working days per single request is capped (`app.leave.max-days-per-request`, default `30`).
3. **Overlap Prevention**: Employees cannot submit a request overlapping an existing `PENDING` or `APPROVED` request.
4. **Balance Enforcement**: Paid leave types (`ANNUAL`, `SICK`, `CASUAL`) verify remaining yearly quota on submission and re-verify atomically on approval.
5. **Status Lifecycle & Separation of Duties**:
   - Only `PENDING` requests can be approved or rejected.
   - Admins cannot approve or reject their own leave requests.
   - Optimistic locking (`@Version`) prevents concurrent approval/cancellation race conditions.

---

## 3. MySQL Setup & Running Locally

### Prerequisites
- **JDK 21+** (tested with JDK 23)
- **Apache Maven 3.9+**
- **MySQL 8.0**

### Database Configuration
`src/main/resources/application.yml` connects to MySQL at `localhost:3306/leave_management_db` (auto-creating the database if needed) and supports environment overrides:

| Variable | Default | Description |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/leave_management_db?createDatabaseIfNotExist=true&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` | JDBC URL |
| `DB_USERNAME` | `root` | MySQL username |
| `DB_PASSWORD` | `root` | MySQL password |
| `JWT_SECRET` | *(dev base64 key)* | Base64-encoded 256+ bit HMAC secret |
| `SERVER_PORT` | `8080` | HTTP server port |

A reference DDL script is also included at [`database/schema.sql`](database/schema.sql).

### Run the Application
```bash
mvn spring-boot:run
```

### Run the Test Suite
Tests run against an in-memory H2 database configured in MySQL compatibility mode (`application-test.yml`):
```bash
mvn test
```

### Seeded Development Accounts
When `app.seed.enabled=true` (default) and the `employees` table is empty, `DataInitializer` seeds:
- **Admin**: `admin@company.com` / `Admin@123` (`EMP-001`)
- **Employee 1**: `alice@company.com` / `Employee@123` (`EMP-002`)
- **Employee 2**: `bob@company.com` / `Employee@123` (`EMP-003`)

Interactive API documentation is available at: `http://localhost:8080/swagger-ui.html`

---

## 4. REST API Reference

### Authentication (`/api/auth`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` | `/api/auth/register` | Public | Register a new employee account |
| `POST` | `/api/auth/login` | Public | Authenticate and obtain a JWT |
| `GET` | `/api/auth/me` | Authenticated | Get the current user's profile |

### Employee Leave Workflows (`/api/leaves`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `POST` | `/api/leaves` | Authenticated | Submit a new leave request |
| `GET` | `/api/leaves` | Authenticated | View personal leave history (`status`, `leaveType`, `page`, `size`, `sortBy`, `direction`) |
| `GET` | `/api/leaves/{id}` | Authenticated | View a specific personal leave request |
| `PATCH` | `/api/leaves/{id}/cancel` | Authenticated | Cancel a `PENDING` or upcoming `APPROVED` request |
| `GET` | `/api/leaves/balances` | Authenticated | View personal yearly leave balances (`?year=2026`) |

### Admin Workflows (`/api/admin`)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/admin/leaves` | `ADMIN` | List/filter all leave requests (`employeeId`, `status`, `leaveType`, pagination) |
| `GET` | `/api/admin/leaves/{id}` | `ADMIN` | View any leave request |
| `PATCH` | `/api/admin/leaves/{id}/approve` | `ADMIN` | Approve a `PENDING` leave request and deduct balance |
| `PATCH` | `/api/admin/leaves/{id}/reject` | `ADMIN` | Reject a `PENDING` leave request (requires `comment`) |
| `GET` | `/api/admin/employees` | `ADMIN` | List all employees (paginated) |
| `GET` | `/api/admin/employees/{id}` | `ADMIN` | Get employee details |
| `POST` | `/api/admin/employees` | `ADMIN` | Create an employee or admin account |
| `PATCH` | `/api/admin/employees/{id}/status` | `ADMIN` | Activate or deactivate an employee |
| `PATCH` | `/api/admin/employees/{id}/role` | `ADMIN` | Update an employee's role |
| `GET` | `/api/admin/employees/{id}/balances` | `ADMIN` | View an employee's leave balances |


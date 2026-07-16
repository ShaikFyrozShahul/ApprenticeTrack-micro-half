# ApprenticeTrack — Monolith → Microservices Migration Plan

Source monolith: `com.cts.springboot` (Spring Boot 3, Java 21, Maven, MySQL).
Target: 6 business services + shared infrastructure (Config Server, Eureka, API Gateway, Spring Security, JWT, OpenFeign, Resilience4j).

Entities in the monolith reference each other **by ID (`Long`)**, not by JPA relationships. This is the key enabler: the domain can be split cleanly, with cross-domain references becoming Feign calls (or accepted as loosely-coupled foreign IDs).

---

## 1. Service Boundaries

| Service | Bounded context | Base API paths |
|---|---|---|
| **auth-service** | Identity, credentials, roles, sessions | `/api/auth`, `/api/users`, `/api/roles` |
| **training-service** | Trainees, courses, batches, enrollments, institutes | `/api/trainees`, `/api/trade-courses`, `/api/batches`, `/api/enrollments` |
| **assessment-service** | Competency units/results, trade tests & results, reassessments, assessors, certificates | `/api/competency-units`, `/api/competency-results`, `/api/trade-tests`, `/api/trade-test-results`, `/api/reassessments`, `/api/assessors`, `/api/certificates` |
| **placement-service** | Employers, vacancies, placements | `/api/employers`, `/api/vacancies`, `/api/placements` |
| **ojt-stipend-service** | OJT logs, attendance summaries, stipend disbursements | `/api/ojt-logs`, `/api/stipend-disbursements` |
| **platform-service** | Notifications, email, audit logs, dashboard aggregation | `/api/notifications`, `/api/audit-logs`, `/api/dashboard` |

---

## 2. Entity Ownership

Each entity is owned by exactly one service (writes only through the owner). Foreign IDs pointing at other services are *reference IDs*, not FKs.

| Service | Owned entities | Foreign reference IDs (owned elsewhere) |
|---|---|---|
| **auth-service** | `User`, `Role`, `UserRole`, `RefreshToken`, `PasswordResetToken`, `LoginAttempt` | — |
| **training-service** | `Trainee`, `TradeCourse`, `TrainingBatch`, `CourseEnrollment`, `Institute` | `userID`→auth, `trainerID`/`venueID`→auth/institute |
| **assessment-service** | `CompetencyUnit`, `CompetencyResult`, `TradeTest`, `TradeTestResult`, `Reassessment`, `TradeCertificate` | `traineeID`/`courseID`/`batchID`→training, `assessorID`/`assessedByID`/`issuedByID`→auth, `venueID`→institute |
| **placement-service** | `Employer`, `ApprenticeshipVacancy`, `Placement` | `traineeID`→training, no cross-write |
| **ojt-stipend-service** | `OJTLog`, `OJTAttendanceSummary`, `StipendDisbursement` | `placementID`→placement, `traineeID`→training |
| **platform-service** | `Notification`, `AuditLog` | `userID`→auth |

`Institute` is owned by training-service (venue/trainer master data); if venue management grows it can later split out.

---

## 3. Module Ownership (controllers / services)

### auth-service
- Controllers: `AuthController`, `UserController`, `RoleController`
- Services: `AuthService(Impl)`, `UserService(Impl)`, `RoleService(Impl)`, `PasswordResetService(Impl)`, `LoginRateLimiterService`
- Security: JWT issuance (login, refresh, reset) is the authority here.

### training-service
- Controllers: `TraineeController`, `TradeCourseController`, `BatchController`, `EnrollmentController`
- Services: `TraineeService(Impl)`, `TradeCourseService(Impl)`, `BatchService(Impl)`, `EnrollmentService(Impl)`

### assessment-service
- Controllers: `CompetencyUnitController`, `CompetencyResultController`, `TradeTestController`, `TradeTestResultController`, `ReassessmentController`, `AssessorController`, `CertificateController`
- Services: `CompetencyUnitService(Impl)`, `CompetencyResultService(Impl)`, `TradeTestService(Impl)`, `TradeTestResultService(Impl)`, `ReassessmentService(Impl)`, `AssessorService(Impl)`, `CertificateService(Impl)`, `SimplePdfWriter`

### placement-service
- Controllers: `EmployerController`, `VacancyController`, `PlacementController`
- Services: `EmployerService(Impl)`, `VacancyService(Impl)`, `PlacementService(Impl)`, `VacancyExpiryScheduler`

### ojt-stipend-service
- Controllers: `OJTLogController`, `StipendController`
- Services: `OJTLogService(Impl)`, `StipendService(Impl)`

### platform-service
- Controllers: `NotificationController`, `AuditLogController`, `DashboardController`
- Services: `NotificationService(Impl)`, `NotificationDispatcher(Impl)`, `AuditService(Impl)`, `DashboardService(Impl)`, `EmailService(Impl)`
- Owns cross-cutting **email + notification dispatch** and **audit log sink**; other services call it via Feign.

---

## 4. Database Ownership (database-per-service)

Split the single MySQL schema into one schema per service. No cross-schema joins.

| Service | Schema | Tables |
|---|---|---|
| auth-service | `apprentice_auth` | `users`, `roles`, `user_roles`, `refresh_tokens`, `password_reset_tokens`, `login_attempts` |
| training-service | `apprentice_training` | `trainees`, `trade_courses`, `training_batches`, `course_enrollments`, `institutes` |
| assessment-service | `apprentice_assessment` | `competency_units`, `competency_results`, `trade_tests`, `trade_test_results`, `reassessments`, `trade_certificates` |
| placement-service | `apprentice_placement` | `employers`, `apprenticeship_vacancies`, `placements` |
| ojt-stipend-service | `apprentice_ojt_stipend` | `ojt_logs`, `ojt_attendance_summaries`, `stipend_disbursements` |
| platform-service | `apprentice_platform` | `notifications`, `audit_logs` |

Rules:
- Cross-service data is fetched at runtime via Feign, never by joining another service's tables.
- Existing FK constraints that cross a boundary are dropped; integrity is enforced by the owning service + Feign validation.

---

## 5. Inter-Service Communication

Synchronous REST via OpenFeign + Eureka service discovery; every call wrapped with Resilience4j (circuit breaker, retry, timeout, fallback).

Dependency direction (caller → provider):

```
auth-service          → platform-service        (send reset/welcome email)
training-service      → auth-service            (validate userID / trainer)
assessment-service    → training-service        (validate trainee/course/batch/unit)
assessment-service    → auth-service            (validate assessor user)
placement-service     → training-service        (validate trainee, update trainee status → Placed)
ojt-stipend-service   → placement-service       (validate placement, get placement dates)
ojt-stipend-service   → training-service        (trainee lookup)
platform-service      → ALL services            (dashboard metric aggregation)
ALL services          → platform-service        (dispatch notification + write audit log)
```

- **Notifications & audit** are fan-in to platform-service (every service is a client of it).
- **Dashboard** is fan-out from platform-service (it is a client of every service).
- auth-service must not depend on any business service (only platform-service for email); it is the root of trust.

Event-driven messaging (Kafka/RabbitMQ) is a recommended **future** enhancement for notifications/audit to remove the synchronous coupling; initial migration uses Feign.

---

## 6. Feign Communication Plan

One Feign client interface per (consumer → provider) edge, placed in the consumer's `client` package, guarded by a Resilience4j fallback.

| Consumer | Feign client | Provider | Purpose |
|---|---|---|---|
| training | `AuthClient` | auth-service | verify user exists / role |
| assessment | `TrainingClient` | training-service | verify trainee, course, batch, unit ownership |
| assessment | `AuthClient` | auth-service | verify assessor is a valid user |
| placement | `TrainingClient` | training-service | verify trainee; set trainee status to `Placed` |
| ojt-stipend | `PlacementClient` | placement-service | verify placement, fetch placement window |
| ojt-stipend | `TrainingClient` | training-service | trainee lookup |
| platform | `AuthClient`, `TrainingClient`, `AssessmentClient`, `PlacementClient`, `OjtStipendClient` | all | dashboard aggregation |
| all business services | `PlatformClient` | platform-service | `POST /api/notifications`, `POST /api/audit-logs` |
| auth | `PlatformClient` | platform-service | send email |

Cross-cutting Feign concerns:
- **Auth propagation**: a `RequestInterceptor` forwards the incoming `Authorization` (JWT) header on outbound Feign calls.
- **Resilience4j**: `@CircuitBreaker` + `@Retry` + `@TimeLimiter` on each client method with a fallback returning cached/degraded data (e.g. dashboard shows partial metrics if one service is down).
- **DTO contracts**: response DTOs of the provider are duplicated as lightweight request/response contracts in the consumer's `dto` (or a shared `-contracts` artifact) — no entity sharing across services.

---

## 7. Gateway Routing Plan

Spring Cloud Gateway, discovery-backed (`lb://`) routing by path prefix. Gateway also performs first-line JWT validation and forwards claims.

| Route id | Path predicate | Target (Eureka) |
|---|---|---|
| auth | `/api/auth/**`, `/api/users/**`, `/api/roles/**` | `lb://auth-service` |
| training | `/api/trainees/**`, `/api/trade-courses/**`, `/api/batches/**`, `/api/enrollments/**` | `lb://training-service` |
| assessment | `/api/competency-units/**`, `/api/competency-results/**`, `/api/trade-tests/**`, `/api/trade-test-results/**`, `/api/reassessments/**`, `/api/assessors/**`, `/api/certificates/**` | `lb://assessment-service` |
| placement | `/api/employers/**`, `/api/vacancies/**`, `/api/placements/**` | `lb://placement-service` |
| ojt-stipend | `/api/ojt-logs/**`, `/api/stipend-disbursements/**` | `lb://ojt-stipend-service` |
| platform | `/api/notifications/**`, `/api/audit-logs/**`, `/api/dashboard/**` | `lb://platform-service` |

- **Public routes** (no JWT): `/api/auth/login`, `/api/auth/refresh`, `/api/auth/forgot-password`, `/api/auth/reset-password`, Swagger endpoints.
- All other routes require a valid JWT (gateway filter); role checks stay in each service (`RolePermissionFilter`).
- Existing API paths are unchanged, so external clients need no changes.

---

## 8. Migration Strategy

**Phase 0 — Infrastructure scaffolding**
1. Stand up Config Server, Eureka Server, API Gateway as new modules.
2. Externalize `application.properties` into the Config Server repo, one profile per service.
3. Create a parent Maven aggregator (or independent repos) + a shared `common`/`security` library module.

**Phase 1 — Extract shared kernel**
- Move JWT + security scaffolding (`JwtUtil`, `JwtAuthFilter`, `SecurityConfig`, `RolePermissionFilter`, `RestAccessDeniedHandler`, `OpenApiConfig`), the AOP logging aspect, `GlobalExceptionHandler` base, and generic exceptions into a shared library consumed by every service.

**Phase 2 — Carve services (Strangler Fig, in dependency order)**
1. **auth-service** first (root of trust, no business dependencies).
2. **training-service** (depended on by most others).
3. **platform-service** (notifications/audit/email; needed as a client target early).
4. **assessment-service**, **placement-service**.
5. **ojt-stipend-service** last (depends on placement + training).
- For each service: create the module, move owned entities/repos/services/controllers/DTOs/mappers/exceptions, split its schema, introduce Feign clients for the cross-domain reads it previously did in-process, add Resilience4j fallbacks, register with Eureka, add the gateway route.
- Route traffic through the gateway to the new service while the monolith still serves not-yet-migrated paths (strangler).

**Phase 3 — Database split**
- Migrate each service's tables into its own schema; remove cross-boundary FK constraints; backfill/replicate reference data as needed.

**Phase 4 — Cut over & decommission**
- Once all paths are served by microservices, remove the monolith module.

**Phase 5 — Hardening**
- Per-service tests (JUnit 5 + Mockito), contract tests for Feign edges, circuit-breaker tuning, centralized logging to `spring.log`, and (recommended) move notifications/audit to async messaging.

Cross-cutting during every phase: keep public API paths stable; log service + controller methods via Spring AOP; use `PagingAndSortingRepository` unless a `JpaRepository` capability is required; never regenerate/duplicate existing files — move and adapt.

---

## 9. Files to Move per Microservice

> `model/` → target `entity/` package. `security/`, shared `exception/GlobalExceptionHandler`, and AOP logging aspect go to the shared library and are reused by all services. Each service keeps only the exceptions it throws.

### → auth-service
- **entity**: `User`, `Role`, `UserRole`, `RefreshToken`, `PasswordResetToken`, `LoginAttempt`
- **repository**: `UserRepository`, `RoleRepository`, `UserRoleRepository`, `RefreshTokenRepository`, `PasswordResetTokenRepository`, `LoginAttemptRepository`
- **service**: `AuthService(Impl)`, `UserService(Impl)`, `RoleService(Impl)`, `PasswordResetService(Impl)`, `LoginRateLimiterService`
- **controller**: `AuthController`, `UserController`, `RoleController`
- **dto**: `LoginRequestDTO`, `LoginResponseDTO`, `RefreshTokenRequestDTO`, `RefreshTokenResponseDTO`, `ForgotPasswordRequestDTO`, `ResetPasswordRequestDTO`, `UserRegistrationRequestDTO`, `UserRegistrationResponseDTO`, `UserRolesResponseDTO`, `RoleCreateRequestDTO`, `RoleUpdateRequestDTO`, `RoleResponseDTO`, `RoleStatusUpdateRequestDTO`, `RoleAssignmentRequestDTO`, `MessageResponseDTO`
- **exception**: `AccountLockedException`, `InvalidCredentialsException`, `InvalidRefreshTokenException`, `InvalidResetTokenException`, `ResetTokenExpiredException`, `ResetTokenAlreadyUsedException`, `PasswordResetRateLimitException`, `PasswordMismatchException`, `WeakPasswordException`, `DuplicateEmailException`, `UserNotFoundException`, `UserInactiveException`, `DuplicateRoleException`, `DuplicateRoleAssignmentException`, `RoleNotFoundException`, `RoleInUseException`, `RoleInactiveException`, `RoleAssignmentNotFoundException`, `RoleAccessDeniedException`
- **new**: `PlatformClient` (email) + Resilience4j fallback

### → training-service
- **entity**: `Trainee`, `TradeCourse`, `TrainingBatch`, `CourseEnrollment`, `Institute`
- **repository**: `TraineeRepository`, `TradeCourseRepository`, `TrainingBatchRepository`, `CourseEnrollmentRepository`, `InstituteRepository`
- **service**: `TraineeService(Impl)`, `TradeCourseService(Impl)`, `BatchService(Impl)`, `EnrollmentService(Impl)`
- **controller**: `TraineeController`, `TradeCourseController`, `BatchController`, `EnrollmentController`
- **dto**: `Trainee*DTO`, `TradeCourse*DTO`, `Batch*DTO`, `Enrollment*DTO`
- **validation**: `EndDateAfterStartDate`, `EndDateAfterStartDateValidator`
- **exception**: `TraineeNotFoundException`, `TraineeNotEligibleException`, `TraineeNotEnrolledException`, `CourseNotFoundException`, `CourseHasEnrollmentsException`, `DuplicateTradeCodeException`, `InvalidCourseDurationException`, `BatchNotFoundException`, `BatchFullException`, `BatchCourseMismatchException`, `BatchHasEnrolledTraineesException`, `DuplicateBatchCodeException`, `EnrollmentNotFoundException`, `DuplicateEnrollmentException`, `InvalidEnrollmentStatusTransitionException`, `InstituteNotFoundException`
- **new**: `AuthClient` (+ fallback), `PlatformClient` (notify/audit)

### → assessment-service
- **entity**: `CompetencyUnit`, `CompetencyResult`, `TradeTest`, `TradeTestResult`, `Reassessment`, `TradeCertificate`
- **repository**: `CompetencyUnitRepository`, `CompetencyResultRepository`, `TradeTestRepository`, `TradeTestResultRepository`, `ReassessmentRepository`, `TradeCertificateRepository`
- **service**: `CompetencyUnitService(Impl)`, `CompetencyResultService(Impl)`, `TradeTestService(Impl)`, `TradeTestResultService(Impl)`, `ReassessmentService(Impl)`, `AssessorService(Impl)`, `CertificateService(Impl)`, `SimplePdfWriter`
- **controller**: `CompetencyUnitController`, `CompetencyResultController`, `TradeTestController`, `TradeTestResultController`, `ReassessmentController`, `AssessorController`, `CertificateController`
- **dto**: `CompetencyUnit*DTO`, `CompetencyResult*DTO`, `Bulk*ResultDTO`, `ComputeResultsRequestDTO`, `TradeTest*DTO`, `TradeTestResult*DTO`, `Reassessment*DTO`, `Assessor*DTO`, `AssignAssessorRequestDTO`, `Bulk(Publish|Approve)*DTO`, `Certificate*DTO`
- **exception**: `CompetencyUnitNotFoundException`, `CompetencyUnitInUseException`, `DuplicateUnitCodeException`, `UnitCourseMismatchException`, `DuplicateCompetencyResultException`, `InvalidMarksException`, `ResultAlreadyPublishedException`, `NoPassingResultException`, `TradeTestNotFoundException`, `TradeTestNotEditableException`, `DuplicateTradeTestException`, `TestNotConductedException`, `InvalidTradeTestStatusTransitionException`, `TradeTestResultNotFoundException`, `ReassessmentNotFoundException`, `ReassessmentNotEligibleException`, `MaxReassessmentAttemptsException`, `InvalidReassessmentDateException`, `InvalidAssessorException`, `AssessorScheduleConflictException`, `CertificateNotFoundException`, `CertificateNotRevocableException`, `DuplicateCertificateException`
- **new**: `TrainingClient`, `AuthClient`, `PlatformClient` (+ fallbacks)

### → placement-service
- **entity**: `Employer`, `ApprenticeshipVacancy`, `Placement`
- **repository**: `EmployerRepository`, `ApprenticeshipVacancyRepository`, `PlacementRepository`
- **service**: `EmployerService(Impl)`, `VacancyService(Impl)`, `PlacementService(Impl)`, `VacancyExpiryScheduler`
- **controller**: `EmployerController`, `VacancyController`, `PlacementController`
- **dto**: `Employer*DTO`, `Vacancy*DTO`, `Placement*DTO`
- **exception**: `EmployerNotFoundException`, `EmployerNotActiveException`, `DuplicateEmployerException`, `VacancyNotFoundException`, `VacancyNotOpenException`, `VacancyExpiredException`, `VacancyAlreadyFilledException`, `PlacementNotFoundException`, `DuplicatePlacementException`, `ActivePlacementsExistException`, `InvalidPlacementStatusTransitionException`
- **new**: `TrainingClient`, `PlatformClient` (+ fallbacks)

### → ojt-stipend-service
- **entity**: `OJTLog`, `OJTAttendanceSummary`, `StipendDisbursement`
- **repository**: `OJTLogRepository`, `OJTAttendanceSummaryRepository`, `StipendDisbursementRepository`
- **service**: `OJTLogService(Impl)`, `StipendService(Impl)`
- **controller**: `OJTLogController`, `StipendController`
- **dto**: `OJTLog*DTO`, `Stipend*DTO`, `BulkApproveResponseDTO`
- **exception**: `OJTLogNotFoundException`, `InvalidOJTLogStatusException`, `UnauthorizedSupervisorException`, `NoApprovedAttendanceException`, `StipendDisbursementNotFoundException`, `DuplicateStipendDisbursementException`, `InvalidStipendStatusTransitionException`
- **new**: `PlacementClient`, `TrainingClient`, `PlatformClient` (+ fallbacks)

### → platform-service
- **entity**: `Notification`, `AuditLog`
- **repository**: `NotificationRepository`, `AuditLogRepository`
- **service**: `NotificationService(Impl)`, `NotificationDispatcher(Impl)`, `AuditService(Impl)`, `DashboardService(Impl)`, `EmailService(Impl)`
- **controller**: `NotificationController`, `AuditLogController`, `DashboardController`
- **config**: `AsyncConfig` (async notification/email dispatch)
- **dto**: `Notification*DTO`, `AuditLogResponseDTO`, `Dashboard*DTO`, `DashboardMetricDTO`, `TrendIndicator`, `TrendIndicator`
- **exception**: `NotificationNotFoundException`, `NotificationAccessDeniedException`, `InvalidNotificationStatusException`
- **new**: `AuthClient`, `TrainingClient`, `AssessmentClient`, `PlacementClient`, `OjtStipendClient` for dashboard aggregation (+ fallbacks)

### → shared library (all services)
- **security**: `JwtUtil`, `JwtAuthFilter`, `SecurityConfig`, `RolePermissionFilter`, `RestAccessDeniedHandler`, `OpenApiConfig`
- **exception**: `GlobalExceptionHandler`, plus generic ones (`InvalidStatusTransitionException`)
- AOP logging aspect (to be created under `aspect/`, per project instructions)
- Feign `RequestInterceptor` for JWT propagation, common Resilience4j config

### Stays / retired
- `ApprenticeTrackApIsApplication`, `ServletInitializer`, root `pom.xml`, `application.properties` — retired when the monolith is decommissioned; each service gets its own bootstrap class, `pom.xml`, and config (externalized to Config Server).

---

## 10. Key Risks & Notes
- **Distributed transactions**: flows that spanned entities in-process (e.g. placement → set trainee `Placed`, stipend → read placement window, certificate issuance after passing result) become multi-service. Use Feign calls with idempotency; adopt Saga/outbox if strict consistency is later required.
- **Assessor identity**: `assessorID`/`trainerID` are `User` IDs in auth-service — assessment/training validate them via `AuthClient`.
- **Dashboard availability**: must degrade gracefully (Resilience4j fallbacks) when a source service is down.
- **Auth propagation**: every Feign hop must forward the JWT so downstream role checks work.
</content>
</invoke>
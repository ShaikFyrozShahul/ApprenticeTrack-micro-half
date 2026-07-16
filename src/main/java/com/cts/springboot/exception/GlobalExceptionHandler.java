package com.cts.springboot.exception;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    // 400 - Validation errors (field-level)
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationErrors(
            MethodArgumentNotValidException ex) {

        Map<String, String> fieldErrors = new HashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(err -> fieldErrors.put(err.getField(), err.getDefaultMessage()));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("error", "Validation Failed");
        body.put("fieldErrors", fieldErrors);

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    // 400 - Invalid enrollment status transition
    @ExceptionHandler(InvalidEnrollmentStatusTransitionException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidEnrollmentTransition(InvalidEnrollmentStatusTransitionException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Invalid placement status transition
    @ExceptionHandler(InvalidPlacementStatusTransitionException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidPlacementTransition(InvalidPlacementStatusTransitionException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Invalid OJT log status for approval/rejection
    @ExceptionHandler(InvalidOJTLogStatusException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidOJTLogStatus(InvalidOJTLogStatusException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Invalid assessor (referenced user is not an Assessor)
    @ExceptionHandler(InvalidAssessorException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidAssessor(InvalidAssessorException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Batch does not belong to the specified course
    @ExceptionHandler(BatchCourseMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleBatchCourseMismatch(BatchCourseMismatchException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Invalid trade test status transition
    @ExceptionHandler(InvalidTradeTestStatusTransitionException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidTradeTestTransition(InvalidTradeTestStatusTransitionException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Competency result validation failures
    @ExceptionHandler(TestNotConductedException.class)
    public ResponseEntity<Map<String, Object>> handleTestNotConducted(TestNotConductedException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    @ExceptionHandler(TraineeNotEnrolledException.class)
    public ResponseEntity<Map<String, Object>> handleTraineeNotEnrolled(TraineeNotEnrolledException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    @ExceptionHandler(UnitCourseMismatchException.class)
    public ResponseEntity<Map<String, Object>> handleUnitCourseMismatch(UnitCourseMismatchException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    @ExceptionHandler(InvalidMarksException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidMarks(InvalidMarksException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Publishing a non-Draft trade-test result
    @ExceptionHandler(ResultAlreadyPublishedException.class)
    public ResponseEntity<Map<String, Object>> handleResultAlreadyPublished(ResultAlreadyPublishedException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - No passing published result for certificate generation
    @ExceptionHandler(NoPassingResultException.class)
    public ResponseEntity<Map<String, Object>> handleNoPassingResult(NoPassingResultException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Certificate not revocable (not in Issued status)
    @ExceptionHandler(CertificateNotRevocableException.class)
    public ResponseEntity<Map<String, Object>> handleCertificateNotRevocable(CertificateNotRevocableException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - No approved attendance summary for stipend calculation
    @ExceptionHandler(NoApprovedAttendanceException.class)
    public ResponseEntity<Map<String, Object>> handleNoApprovedAttendance(NoApprovedAttendanceException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Invalid stipend status transition
    @ExceptionHandler(InvalidStipendStatusTransitionException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidStipendTransition(InvalidStipendStatusTransitionException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Invalid notification status transition
    @ExceptionHandler(InvalidNotificationStatusException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidNotificationStatus(InvalidNotificationStatusException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Course duration mismatch (DurationWeeks != ClassroomWeeks + OJTWeeks)
    @ExceptionHandler(InvalidCourseDurationException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidCourseDuration(InvalidCourseDurationException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Trainee not eligible for reassessment
    @ExceptionHandler(ReassessmentNotEligibleException.class)
    public ResponseEntity<Map<String, Object>> handleReassessmentNotEligible(ReassessmentNotEligibleException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Reassessment date violates cooling period
    @ExceptionHandler(InvalidReassessmentDateException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidReassessmentDate(InvalidReassessmentDateException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Maximum reassessment attempts exceeded
    @ExceptionHandler(MaxReassessmentAttemptsException.class)
    public ResponseEntity<Map<String, Object>> handleMaxReassessmentAttempts(MaxReassessmentAttemptsException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Password reset: invalid token
    @ExceptionHandler(InvalidResetTokenException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidResetToken(InvalidResetTokenException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Password reset: expired token
    @ExceptionHandler(ResetTokenExpiredException.class)
    public ResponseEntity<Map<String, Object>> handleResetTokenExpired(ResetTokenExpiredException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Password reset: token already used
    @ExceptionHandler(ResetTokenAlreadyUsedException.class)
    public ResponseEntity<Map<String, Object>> handleResetTokenAlreadyUsed(ResetTokenAlreadyUsedException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Password reset: confirmation mismatch
    @ExceptionHandler(PasswordMismatchException.class)
    public ResponseEntity<Map<String, Object>> handlePasswordMismatch(PasswordMismatchException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Password reset: weak password
    @ExceptionHandler(WeakPasswordException.class)
    public ResponseEntity<Map<String, Object>> handleWeakPassword(WeakPasswordException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", ex.getMessage());
    }

    // 400 - Malformed / unreadable request body (e.g. invalid enum value)
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> handleUnreadableBody(HttpMessageNotReadableException ex) {
        return error(HttpStatus.BAD_REQUEST, "Bad Request", "Malformed or invalid request body");
    }

    // 401 - Invalid credentials
    @ExceptionHandler(InvalidCredentialsException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidCredentials(InvalidCredentialsException ex) {
        return error(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage());
    }

    // 401 - Invalid refresh token
    @ExceptionHandler(InvalidRefreshTokenException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidRefreshToken(InvalidRefreshTokenException ex) {
        return error(HttpStatus.UNAUTHORIZED, "Unauthorized", ex.getMessage());
    }

    // 403 - Inactive user
    @ExceptionHandler(UserInactiveException.class)
    public ResponseEntity<Map<String, Object>> handleUserInactive(UserInactiveException ex) {
        return error(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage());
    }

    // 403 - Notification belongs to another user
    @ExceptionHandler(NotificationAccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleNotificationAccessDenied(NotificationAccessDeniedException ex) {
        return error(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage());
    }

    // 403 - Unauthorized supervisor (not linked to the placement)
    @ExceptionHandler(UnauthorizedSupervisorException.class)
    public ResponseEntity<Map<String, Object>> handleUnauthorizedSupervisor(UnauthorizedSupervisorException ex) {
        return error(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage());
    }

    // 403 - Employer not active (Suspended/Deregistered cannot post vacancies)
    @ExceptionHandler(EmployerNotActiveException.class)
    public ResponseEntity<Map<String, Object>> handleEmployerNotActive(EmployerNotActiveException ex) {
        return error(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage());
    }

    // 403 - RBAC permission denied (programmatic permission check)
    @ExceptionHandler(RoleAccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleRoleAccessDenied(RoleAccessDeniedException ex) {
        return error(HttpStatus.FORBIDDEN, "Forbidden", ex.getMessage());
    }

    // 403 - Spring Security authorization failure (@PreAuthorize / URL rules)
    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<Map<String, Object>> handleAccessDenied(
            org.springframework.security.access.AccessDeniedException ex) {
        return error(HttpStatus.FORBIDDEN, "Forbidden",
                "Access denied: you do not have permission to perform this action.");
    }

    // 404 - User not found
    @ExceptionHandler(UserNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleUserNotFound(UserNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Trainee not found
    @ExceptionHandler(TraineeNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleTraineeNotFound(TraineeNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Employer not found
    @ExceptionHandler(EmployerNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleEmployerNotFound(EmployerNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Vacancy not found
    @ExceptionHandler(VacancyNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleVacancyNotFound(VacancyNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Batch not found
    @ExceptionHandler(BatchNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleBatchNotFound(BatchNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Course not found
    @ExceptionHandler(CourseNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleCourseNotFound(CourseNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Enrollment not found
    @ExceptionHandler(EnrollmentNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleEnrollmentNotFound(EnrollmentNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Placement not found
    @ExceptionHandler(PlacementNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handlePlacementNotFound(PlacementNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - OJT log not found
    @ExceptionHandler(OJTLogNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleOJTLogNotFound(OJTLogNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Trade test not found
    @ExceptionHandler(TradeTestNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleTradeTestNotFound(TradeTestNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Notification not found
    @ExceptionHandler(NotificationNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleNotificationNotFound(NotificationNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Certificate not found
    @ExceptionHandler(CertificateNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleCertificateNotFound(CertificateNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Stipend disbursement not found
    @ExceptionHandler(StipendDisbursementNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleStipendNotFound(StipendDisbursementNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Trade test result not found
    @ExceptionHandler(TradeTestResultNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleTradeTestResultNotFound(TradeTestResultNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Competency unit not found
    @ExceptionHandler(CompetencyUnitNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleCompetencyUnitNotFound(CompetencyUnitNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Reassessment not found
    @ExceptionHandler(ReassessmentNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleReassessmentNotFound(ReassessmentNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Institute not found
    @ExceptionHandler(InstituteNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleInstituteNotFound(InstituteNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Role not found
    @ExceptionHandler(RoleNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleRoleNotFound(RoleNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 404 - Role assignment not found
    @ExceptionHandler(RoleAssignmentNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleRoleAssignmentNotFound(RoleAssignmentNotFoundException ex) {
        return error(HttpStatus.NOT_FOUND, "Not Found", ex.getMessage());
    }

    // 409 - Duplicate email
    @ExceptionHandler(DuplicateEmailException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateEmail(DuplicateEmailException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate employer
    @ExceptionHandler(DuplicateEmployerException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateEmployer(DuplicateEmployerException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate role name
    @ExceptionHandler(DuplicateRoleException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateRole(DuplicateRoleException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate role assignment (user already holds the role)
    @ExceptionHandler(DuplicateRoleAssignmentException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateRoleAssignment(DuplicateRoleAssignmentException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Role still assigned to users, cannot delete
    @ExceptionHandler(RoleInUseException.class)
    public ResponseEntity<Map<String, Object>> handleRoleInUse(RoleInUseException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Role inactive / invalid status change
    @ExceptionHandler(RoleInactiveException.class)
    public ResponseEntity<Map<String, Object>> handleRoleInactive(RoleInactiveException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Assessor already assigned to another test on the same date
    @ExceptionHandler(AssessorScheduleConflictException.class)
    public ResponseEntity<Map<String, Object>> handleAssessorScheduleConflict(AssessorScheduleConflictException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate trade code
    @ExceptionHandler(DuplicateTradeCodeException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateTradeCode(DuplicateTradeCodeException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Course has active enrollments, cannot delete
    @ExceptionHandler(CourseHasEnrollmentsException.class)
    public ResponseEntity<Map<String, Object>> handleCourseHasEnrollments(CourseHasEnrollmentsException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate competency unit code within a course
    @ExceptionHandler(DuplicateUnitCodeException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateUnitCode(DuplicateUnitCodeException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Competency unit linked to assessment results, cannot delete
    @ExceptionHandler(CompetencyUnitInUseException.class)
    public ResponseEntity<Map<String, Object>> handleCompetencyUnitInUse(CompetencyUnitInUseException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate batch code within course
    @ExceptionHandler(DuplicateBatchCodeException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateBatchCode(DuplicateBatchCodeException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Invalid status transition
    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ResponseEntity<Map<String, Object>> handleInvalidStatusTransition(InvalidStatusTransitionException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Active placements block deregistration
    @ExceptionHandler(ActivePlacementsExistException.class)
    public ResponseEntity<Map<String, Object>> handleActivePlacements(ActivePlacementsExistException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Trainees enrolled, batch cannot be deleted
    @ExceptionHandler(BatchHasEnrolledTraineesException.class)
    public ResponseEntity<Map<String, Object>> handleBatchHasTrainees(BatchHasEnrolledTraineesException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate enrollment (same trainee + course + batch)
    @ExceptionHandler(DuplicateEnrollmentException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateEnrollment(DuplicateEnrollmentException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate certificate (same trainee + course)
    @ExceptionHandler(DuplicateCertificateException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateCertificate(DuplicateCertificateException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate stipend disbursement (same trainee + placement + month + year)
    @ExceptionHandler(DuplicateStipendDisbursementException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateStipend(DuplicateStipendDisbursementException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate competency result (same test + trainee + unit)
    @ExceptionHandler(DuplicateCompetencyResultException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateCompetencyResult(DuplicateCompetencyResultException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate trade test (same course + batch + date)
    @ExceptionHandler(DuplicateTradeTestException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicateTradeTest(DuplicateTradeTestException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Trade test not editable (not in Scheduled status)
    @ExceptionHandler(TradeTestNotEditableException.class)
    public ResponseEntity<Map<String, Object>> handleTradeTestNotEditable(TradeTestNotEditableException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Duplicate placement (trainee already has an active placement)
    @ExceptionHandler(DuplicatePlacementException.class)
    public ResponseEntity<Map<String, Object>> handleDuplicatePlacement(DuplicatePlacementException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Trainee not eligible for placement
    @ExceptionHandler(TraineeNotEligibleException.class)
    public ResponseEntity<Map<String, Object>> handleTraineeNotEligible(TraineeNotEligibleException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Vacancy not open for placement
    @ExceptionHandler(VacancyNotOpenException.class)
    public ResponseEntity<Map<String, Object>> handleVacancyNotOpen(VacancyNotOpenException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Batch full, cannot enroll
    @ExceptionHandler(BatchFullException.class)
    public ResponseEntity<Map<String, Object>> handleBatchFull(BatchFullException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Vacancy already expired
    @ExceptionHandler(VacancyExpiredException.class)
    public ResponseEntity<Map<String, Object>> handleVacancyExpired(VacancyExpiredException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 409 - Vacancy already filled
    @ExceptionHandler(VacancyAlreadyFilledException.class)
    public ResponseEntity<Map<String, Object>> handleVacancyFilled(VacancyAlreadyFilledException ex) {
        return error(HttpStatus.CONFLICT, "Conflict", ex.getMessage());
    }

    // 429 - Rate limiting / account locked
    @ExceptionHandler(AccountLockedException.class)
    public ResponseEntity<Map<String, Object>> handleAccountLocked(AccountLockedException ex) {
        return error(HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", ex.getMessage());
    }

    // 429 - Too many password-reset requests
    @ExceptionHandler(PasswordResetRateLimitException.class)
    public ResponseEntity<Map<String, Object>> handlePasswordResetRateLimit(PasswordResetRateLimitException ex) {
        return error(HttpStatus.TOO_MANY_REQUESTS, "Too Many Requests", ex.getMessage());
    }

    // 500 - Generic fallback
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, Object>> handleGenericException(Exception ex) {
        return error(HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error", ex.getMessage());
    }

    // ── helper ────────────────────────────────────────────────────────────────

    private ResponseEntity<Map<String, Object>> error(HttpStatus status, String error, String message) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", status.value());
        body.put("error", error);
        body.put("message", message);
        return ResponseEntity.status(status).body(body);
    }
}
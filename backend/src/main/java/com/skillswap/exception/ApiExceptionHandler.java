package com.skillswap.exception;

import jakarta.persistence.EntityNotFoundException;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.sql.SQLException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class ApiExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail forbidden(AccessDeniedException exception) {
        return problem(HttpStatus.FORBIDDEN, "Access is denied.");
    }

    @ExceptionHandler(AuthException.class)
    public ProblemDetail authFailure(AuthException exception) {
        return problem(HttpStatus.UNAUTHORIZED, "Authentication failed.");
    }
    @ExceptionHandler(RequestConflictException.class)
    public ProblemDetail duplicate(RequestConflictException exception) {
        return problem(HttpStatus.CONFLICT, "The email or username is already in use.");
    }
    @ExceptionHandler(ResourceConflictException.class)
    public ProblemDetail resourceConflict(ResourceConflictException e) { return problem(HttpStatus.CONFLICT,e.getMessage()); }
    @ExceptionHandler(InvalidRequestException.class)
    public ProblemDetail invalid(InvalidRequestException exception) {
        return problem(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException exception,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, "Request validation failed.");
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        problem.setProperty("errors", errors);
        return handleExceptionInternal(exception, problem, headers, HttpStatus.BAD_REQUEST, request);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail validation(ConstraintViolationException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Request validation failed.");
    }

    @ExceptionHandler(EntityNotFoundException.class)
    public ProblemDetail notFound(EntityNotFoundException exception) {
        return problem(HttpStatus.NOT_FOUND, "The requested resource was not found.");
    }

    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    public ProblemDetail conflict(RuntimeException exception) {
        return problem(HttpStatus.CONFLICT, "The request conflicts with the current resource state.");
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail badRequest(IllegalArgumentException exception) {
        return problem(HttpStatus.BAD_REQUEST, "The request contains an invalid value.");
    }

    @ExceptionHandler(DataAccessException.class)
    public ProblemDetail unavailable(DataAccessException exception) {
        if (exception.getMostSpecificCause() instanceof SQLException sql &&
                (sql.getErrorCode() == 3819 || (sql.getSQLState() != null && sql.getSQLState().startsWith("23")))) {
            return problem(HttpStatus.CONFLICT, "The request conflicts with the current resource state.");
        }
        return problem(HttpStatus.SERVICE_UNAVAILABLE, "The data service is temporarily unavailable.");
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail unexpected(Exception exception) {
        log.atError().addKeyValue("event","unhandled_api_error")
            .addKeyValue("traceId",org.slf4j.MDC.get("traceId"))
            .addKeyValue("exceptionType",exception.getClass().getSimpleName()).log("Unhandled API error");
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "An unexpected error occurred.");
    }

    private static ProblemDetail problem(HttpStatus status, String detail) {
        return ProblemDetail.forStatusAndDetail(status, detail);
    }
}


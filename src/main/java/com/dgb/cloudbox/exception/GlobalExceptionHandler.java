package com.dgb.cloudbox.exception;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Global Exception Handler to handler customized exceptions and responses
 *
 * @author Iara Santos
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    /**
     * Handle errors in the annotations @Valid and @RequestBody.
     *
     * @param ex the exception being thrown.
     * @param headers the header of the request
     * @param status of the request
     * @param request made to the api
     *
     * @return a ResponseEntity for the response to use.
     */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request
    ) {
        Map<String, List<String>> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(
                fe -> errors.computeIfAbsent(fe.getField(),
                        k -> new ArrayList<>())
                        .add(fe.getDefaultMessage())
        );

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Validation failed"
        );
        pd.setTitle("Invalid Request");
        pd.setProperty("errors", errors);
        return handleExceptionInternal(ex, pd, headers, HttpStatus.BAD_REQUEST, request);
    }

    /**
     * Handle errors in the constraints of @PathVariable and @RequestParam.
     *
     * @param ex the exception being thrown.
     * @param headers the header of the request
     * @param status of the request
     * @param request made to the api
     *
     * @return a ResponseEntity for the response to use.
     */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        List<String> errors = ex.getParameterValidationResults().stream()
                .flatMap(r -> r.getResolvableErrors().stream())
                .map(MessageSourceResolvable::getDefaultMessage)
                .toList();

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Validation failed"
        );
        pd.setProperty("errors", errors);
        return handleExceptionInternal(ex, pd, headers, HttpStatus.BAD_REQUEST, request);
    }

    /**
     * Handle errors in the constraints on service-layer bean annotated with @Validated.
     *
     * @param ex the Constraint Violation thrown.
     *
     * @return a ProblemDetail for the response to use.
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail handleConstraintViolation(ConstraintViolationException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getConstraintViolations().forEach(v ->
                errors.put(v.getPropertyPath().toString(), v.getMessage()));

        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Validation failed");
        pd.setProperty("errors", errors);
        return pd;
    }

    // Your own domain exceptions
    /**
     * Handle domain exceptions.
     *
     * @param ex the Resource not found exception thrown.
     *
     * @return a ProblemDetail for the response to use.
     */
    @ExceptionHandler(ResourceNotFoundException.class)
    public ProblemDetail handleNotFound(ResourceNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    // Catch-all: don't leak internals
    /**
     * Handle any remaining error that is not being handled in this Handler.
     *
     * @param ex the exception being thrown.
     *
     * @return a ProblemDetail for the response to use.
     */
    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
         log.error("Unhandled", ex);
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR, "Unexpected error");
    }

    /**
     * Handle problems changing vm status, will return 409.
     *
     * @param ex the exception being thrown.
     *
     * @return a ProblemDetail for the response to use.
     */
    @ExceptionHandler(InvalidStatusTransitionException.class)
    public ProblemDetail handleInvalidTransition(InvalidStatusTransitionException ex) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                ex.getMessage()
        );
        pd.setProperty("vmId", ex.getVmId());
        pd.setProperty("from", ex.getFrom());
        pd.setProperty("to", ex.getTo());

        return pd;
    }

    /**
     * Handle version/concurrency issues.
     *
     * @param ex the exception being thrown.
     *
     * @return a ProblemDetail for the response to use.
     */
    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    public ProblemDetail handleOptimisticLock(ObjectOptimisticLockingFailureException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.CONFLICT,
                "The virtual machine was modified by another request. Reload it and retry.");
        problem.setTitle("Concurrent modification");
        return problem;
    }

    /**
     * Handle unauthorized exceptions, will return 403.
     *
     * @param ex the exception being thrown.
     *
     * @return a ProblemDetail for the response to use.
     */
    @ExceptionHandler(VmAccessDeniedException.class)
    public ProblemDetail handleAccessDenied(VmAccessDeniedException ex) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                "You are not authorized to access this virtual machine.");
        problem.setTitle("Unauthorized");
        return problem;
    }

    // Database error handling:
    /**
     * Handle Database errors.
     *
     * @param ex the exception being thrown.
     *
     * @return a ProblemDetail for the response to use.
     */
    @ExceptionHandler(DataAccessException.class)
    public ProblemDetail handleDb(DataAccessException ex) {
        log.error("Database error", ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Could not save the VM, please try again later.");
        problem.setTitle("Unexpected error");
        return problem;
    }
}

package com.anazzm.payledger.common;

import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger("ApiError");

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemDetail> handleApi(ApiException ex) {
        return respond(ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(PessimisticLockingFailureException.class)
    ResponseEntity<ProblemDetail> handleContention(PessimisticLockingFailureException ex) {
        return respond(ErrorCode.TRY_AGAIN, "The wallet is busy. Try again with the same Idempotency-Key.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception ex) {
        log.error("error code={} exception={}", ErrorCode.INTERNAL_ERROR, ex.getClass().getSimpleName(), ex);
        return ResponseEntity.internalServerError().body(Problems.of(ErrorCode.INTERNAL_ERROR,
                "Something went wrong. Quote the requestId when reporting it."));
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage()));
        return validationFailed(errors);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getBeanResults().forEach(bean -> bean.getFieldErrors()
                .forEach(error -> errors.putIfAbsent(error.getField(), error.getDefaultMessage())));
        ex.getValueResults().forEach(value -> value.getResolvableErrors()
                .forEach(error -> errors.putIfAbsent(value.getMethodParameter().getParameterName(),
                        error.getDefaultMessage())));
        return validationFailed(errors);
    }

    /** Everything Spring MVC rejects itself: malformed JSON, missing headers, wrong method, unknown path. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ErrorCode code = status.value() == HttpStatus.NOT_FOUND.value() ? ErrorCode.NOT_FOUND
                : status.is5xxServerError() ? ErrorCode.INTERNAL_ERROR : ErrorCode.BAD_REQUEST;
        String detail = body instanceof ProblemDetail problem && problem.getDetail() != null
                ? problem.getDetail() : "The request could not be processed.";
        logRejected(code, status.value());
        return ResponseEntity.status(status).headers(headers).body(Problems.of(status, code, detail));
    }

    private ResponseEntity<Object> validationFailed(Map<String, String> errors) {
        ProblemDetail problem = Problems.of(ErrorCode.VALIDATION_FAILED, "Some fields are invalid.");
        problem.setProperty("errors", errors);
        logRejected(ErrorCode.VALIDATION_FAILED, HttpStatus.BAD_REQUEST.value());
        return ResponseEntity.badRequest().body(problem);
    }

    private ResponseEntity<ProblemDetail> respond(ErrorCode code, String message) {
        logRejected(code, code.status().value());
        return ResponseEntity.status(code.status()).body(Problems.of(code, message));
    }

    private void logRejected(ErrorCode code, int status) {
        log.warn("error code={} status={}", code, status);
    }
}

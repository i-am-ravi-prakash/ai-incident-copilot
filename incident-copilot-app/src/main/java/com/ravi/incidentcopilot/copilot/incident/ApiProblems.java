package com.ravi.incidentcopilot.copilot.incident;

import org.slf4j.MDC;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
class ApiProblems extends ResponseEntityExceptionHandler {
    @Override
    protected org.springframework.http.ResponseEntity<Object> createResponseEntity(Object body,
            org.springframework.http.HttpHeaders headers, org.springframework.http.HttpStatusCode status,
            org.springframework.web.context.request.WebRequest request) {
        if (body instanceof ProblemDetail detail) {
            detail.setProperty("code", switch (status.value()) {
                case 400 -> "INVALID_REQUEST";
                case 404 -> "NOT_FOUND";
                case 409 -> "STATE_CONFLICT";
                case 429 -> "ADMISSION_LIMIT";
                default -> "REQUEST_FAILED";
            });
            if (MDC.get("traceId") != null) {
                detail.setProperty("traceId", MDC.get("traceId"));
            }
        }
        return super.createResponseEntity(body, headers, status, request);
    }
}

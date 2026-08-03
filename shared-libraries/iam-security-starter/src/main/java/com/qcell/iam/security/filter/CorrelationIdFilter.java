/**
 * qcell
 * correlation id filter for distributed tracing
 */
package com.qcell.iam.security.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;

/**
 * adds correlation id to all requests for distributed tracing.
 * correlation id is used to track requests across multiple services.
 * 
 * @since 1.0.0
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    private static final String CORRELATION_ID_HEADER = "X-Correlation-ID";
    private static final String CORRELATION_ID_MDC_KEY = "correlationId";

    /**
     * extracts or generates correlation id and adds it to mdc and response header.
     * 
     * @param request http request
     * @param response http response
     * @param filterChain filter chain
     * @throws ServletException if filter processing fails
     * @throws IOException if io error occurs
     */
    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        try {
            // extract correlation id from request header or generate new one
            String correlationId = request.getHeader(CORRELATION_ID_HEADER);
            if (correlationId == null || correlationId.isBlank()) {
                correlationId = UUID.randomUUID().toString();
                log.debug("generated new correlation id: {}", correlationId);
            } else {
                log.debug("using existing correlation id: {}", correlationId);
            }

            // add to mdc for logging
            MDC.put(CORRELATION_ID_MDC_KEY, correlationId);

            // add to response header
            response.setHeader(CORRELATION_ID_HEADER, correlationId);

            // continue filter chain
            filterChain.doFilter(request, response);

        } finally {
            // clean up mdc to prevent memory leaks
            MDC.remove(CORRELATION_ID_MDC_KEY);
        }
    }

    /**
     * gets correlation id from mdc.
     * 
     * @return correlation id or null if not set
     */
    public static String getCorrelationId() {
        return MDC.get(CORRELATION_ID_MDC_KEY);
    }
}


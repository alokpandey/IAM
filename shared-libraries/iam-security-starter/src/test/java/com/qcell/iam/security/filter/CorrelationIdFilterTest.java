/**
 * qcell
 * unit tests for correlation id filter
 */
package com.qcell.iam.security.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;

/**
 * tests correlation id filter functionality.
 * 
 * @since 1.0.0
 */
@ExtendWith(MockitoExtension.class)
class CorrelationIdFilterTest {

    private CorrelationIdFilter filter;

    @Mock
    private FilterChain filterChain;

    @BeforeEach
    void setUp() {
        filter = new CorrelationIdFilter();
    }

    @Test
    void testGeneratesCorrelationIdWhenNotProvided() throws ServletException, IOException {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        filter.doFilterInternal(request, response, filterChain);

        // then
        String correlationId = response.getHeader("X-Correlation-ID");
        assertNotNull(correlationId, "correlation id should be generated");
        assertFalse(correlationId.isBlank(), "correlation id should not be blank");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void testUsesExistingCorrelationId() throws ServletException, IOException {
        // given
        String existingCorrelationId = "test-correlation-123";
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Correlation-ID", existingCorrelationId);
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        filter.doFilterInternal(request, response, filterChain);

        // then
        String correlationId = response.getHeader("X-Correlation-ID");
        assertEquals(existingCorrelationId, correlationId, 
            "should use existing correlation id");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void testGeneratesNewIdWhenHeaderIsBlank() throws ServletException, IOException {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("X-Correlation-ID", "   ");
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        filter.doFilterInternal(request, response, filterChain);

        // then
        String correlationId = response.getHeader("X-Correlation-ID");
        assertNotNull(correlationId, "correlation id should be generated");
        assertFalse(correlationId.isBlank(), "correlation id should not be blank");
        assertNotEquals("   ", correlationId, "should not use blank header value");
        verify(filterChain).doFilter(request, response);
    }

    @Test
    void testAddsCorrelationIdToResponse() throws ServletException, IOException {
        // given
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();

        // when
        filter.doFilterInternal(request, response, filterChain);

        // then
        assertTrue(response.containsHeader("X-Correlation-ID"), 
            "response should contain correlation id header");
        verify(filterChain).doFilter(request, response);
    }
}


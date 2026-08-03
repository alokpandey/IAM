/*
 * qcell
 */
package com.iam.controller;

import com.iam.service.AuthService;
import com.qcell.iam.common.dto.TokenValidationResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.Map;

/**
 * Mock controller simulating Service-2 API.
 * This service validates the OBO token and returns protected data.
 *
 * NOTE: This controller is only loaded in dev and test profiles for testing purposes.
 */
@Slf4j
@RestController
@RequestMapping("/api/service2")
@RequiredArgsConstructor
@Profile({"dev", "test"})
public class Service2MockController {

    private final AuthService authService;

    /**
     * Simulates Service-2 endpoint that requires OBO token.
     * Flow:
     * 1. Receives OBO token in Authorization header
     * 2. Validates the token using IAM's token validation
     * 3. Verifies the token was issued for Service-2 (audience check)
     * 4. Returns protected data
     */
    @GetMapping("/data")
    public ResponseEntity<Map<String, Object>> getData(
            @RequestHeader("Authorization") String authorizationHeader) {
        
        log.info("service-2: received request with OBO token");
        
        // validate the OBO token
        TokenValidationResponse validation = authService.validateToken(authorizationHeader);
        
        if (!validation.getValid()) {
            log.error("service-2: token validation failed: {}", validation.getError());
            return ResponseEntity.status(401).body(Map.of(
                    "error", "invalid_token",
                    "message", validation.getError()
            ));
        }
        
        log.info("service-2: token validated successfully");
        log.info("service-2: token type: {}", validation.getTokenType());
        log.info("service-2: user: {}", validation.getUser() != null ? validation.getUser().getDisplayName() : "N/A");
        
        // verify this is a user token (OBO tokens should be user tokens)
        if (validation.getUser() == null) {
            log.error("service-2: expected user token but received service principal token");
            return ResponseEntity.status(403).body(Map.of(
                    "error", "forbidden",
                    "message", "service-2 requires user token (OBO flow)"
            ));
        }
        
        // return protected data
        Map<String, Object> response = new HashMap<>();
        response.put("service", "service-2");
        response.put("message", "successfully accessed protected data");
        response.put("data", Map.of(
                "userId", validation.getUser().getId(),
                "userName", validation.getUser().getDisplayName(),
                "userEmail", validation.getUser().getEmail(),
                "timestamp", System.currentTimeMillis()
        ));
        response.put("tokenInfo", Map.of(
                "tokenType", validation.getTokenType()
        ));

        log.info("service-2: returning protected data for user: {}", validation.getUser().getDisplayName());
        return ResponseEntity.ok(response);
    }

    /**
     * Health check endpoint for Service-2.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, String>> health() {
        return ResponseEntity.ok(Map.of(
                "service", "service-2",
                "status", "healthy"
        ));
    }
}


/*
 * qcell
 */
package com.iam.controller;

import com.qcell.iam.common.dto.OboTokenRequest;
import com.qcell.iam.common.dto.TokenResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import java.util.HashMap;
import java.util.Map;

/**
 * Mock controller simulating Service-1 API.
 * This service receives a user token, exchanges it for an OBO token via IAM,
 * and then calls Service-2 with the OBO token.
 *
 * NOTE: This controller is only loaded in dev and test profiles for testing purposes.
 */
@Slf4j
@RestController
@RequestMapping("/api/service1")
@RequiredArgsConstructor
@Profile({"dev", "test"})
public class Service1MockController {

    private final RestTemplate restTemplate;

    @Value("${obo.service1.client-id}")
    private String service1ClientId;

    @Value("${obo.service1.client-secret}")
    private String service1ClientSecret;

    @Value("${obo.service2.scope}")
    private String service2Scope;

    /**
     * Simulates Service-1 endpoint that requires user authentication.
     * Flow:
     * 1. Receives user token in Authorization header
     * 2. Calls IAM OBO endpoint to exchange user token for Service-2 token
     * 3. Calls Service-2 with the OBO token
     * 4. Returns combined response
     */
    @GetMapping("/data")
    public ResponseEntity<Map<String, Object>> getData(
            @RequestHeader("Authorization") String authorizationHeader) {
        
        log.info("service-1: received request with user token");
        
        // extract bearer token
        String userToken = authorizationHeader.replace("Bearer ", "");
        
        // step 1: call IAM OBO endpoint to get token for service-2
        log.info("service-1: calling IAM OBO endpoint to get service-2 token");
        TokenResponse oboTokenResponse = callOboEndpoint(userToken);
        
        // step 2: call service-2 with the OBO token
        log.info("service-1: calling service-2 with OBO token");
        Map<String, Object> service2Response = callService2(oboTokenResponse.getAccessToken());
        
        // step 3: return combined response
        Map<String, Object> response = new HashMap<>();
        response.put("service", "service-1");
        response.put("message", "successfully called service-2 on behalf of user");
        response.put("oboTokenExpiresIn", oboTokenResponse.getExpiresIn());
        response.put("service2Response", service2Response);
        
        log.info("service-1: request completed successfully");
        return ResponseEntity.ok(response);
    }

    /**
     * Calls the IAM OBO endpoint to exchange user token for service-2 token.
     */
    private TokenResponse callOboEndpoint(String userToken) {
        try {
            String oboUrl = "https://helios-dev-apim.azure-api.net/iam/v1/auth/token/obo";
            
            OboTokenRequest request = new OboTokenRequest();
            request.setClientId(service1ClientId);
            request.setClientSecret(service1ClientSecret);
            request.setUserToken(userToken);
            request.setScope(service2Scope);
            request.setRequestedTokenUse("on_behalf_of");
            
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            
            HttpEntity<OboTokenRequest> entity = new HttpEntity<>(request, headers);
            
            ResponseEntity<TokenResponse> response = restTemplate.exchange(
                    oboUrl,
                    HttpMethod.POST,
                    entity,
                    TokenResponse.class
            );
            
            log.info("service-1: received OBO token from IAM");
            return response.getBody();
            
        } catch (Exception e) {
            log.error("service-1: failed to get OBO token: {}", e.getMessage());
            throw new RuntimeException("failed to get OBO token: " + e.getMessage(), e);
        }
    }

    /**
     * Calls Service-2 with the OBO token.
     */
    private Map<String, Object> callService2(String oboToken) {
        try {
            String service2Url = "https://helios-dev-apim.azure-api.net/iam/v1/api/service2/data";
            
            HttpHeaders headers = new HttpHeaders();
            headers.setBearerAuth(oboToken);
            
            HttpEntity<Void> entity = new HttpEntity<>(headers);
            
            ResponseEntity<Map> response = restTemplate.exchange(
                    service2Url,
                    HttpMethod.GET,
                    entity,
                    Map.class
            );
            
            log.info("service-1: received response from service-2");
            return response.getBody();
            
        } catch (Exception e) {
            log.error("service-1: failed to call service-2: {}", e.getMessage());
            throw new RuntimeException("failed to call service-2: " + e.getMessage(), e);
        }
    }
}


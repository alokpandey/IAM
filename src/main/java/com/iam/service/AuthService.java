/**
 * qcell
 * authentication and token management service
 */
package com.iam.service;

import com.azure.core.credential.AccessToken;
import com.azure.core.credential.TokenCredential;
import com.azure.core.credential.TokenRequestContext;
import com.azure.identity.DefaultAzureCredential;
import com.azure.identity.DefaultAzureCredentialBuilder;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.iam.entity.Customer;
import com.iam.entity.User;
import com.iam.exception.AuthenticationFailedException;
import com.iam.repository.UserRepository;
import com.qcell.iam.common.dto.OboTokenRequest;
import com.qcell.iam.common.dto.TokenRequest;
import com.qcell.iam.common.dto.TokenResponse;
import com.qcell.iam.common.dto.TokenValidationResponse;
import com.qcell.iam.common.dto.UserResponse;
import com.qcell.iam.graph.service.UserGraphService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * service for authentication and token management operations.
 * centralizes all azure ad/entra communication.
 *
 * supports two authentication modes:
 * 1. client credentials - uses clientId/clientSecret from request
 * 2. managed identity - uses iam service's managed identity
 *
 * @since 1.0.0
 */
@Service
@Slf4j
public class AuthService {

    private final JwtDecoder jwtDecoder;
    private final JwtDecoder tokenValidationJwtDecoder;
    private final UserRepository userRepository;
    private final UserGraphService userGraphService;
    private final RestTemplate restTemplate;
    private final AuditService auditService;

    public AuthService(
            JwtDecoder jwtDecoder,
            JwtDecoder tokenValidationJwtDecoder,
            UserRepository userRepository,
            UserGraphService userGraphService,
            RestTemplate restTemplate,
            AuditService auditService) {
        this.jwtDecoder = jwtDecoder;
        this.tokenValidationJwtDecoder = tokenValidationJwtDecoder;
        this.userRepository = userRepository;
        this.userGraphService = userGraphService;
        this.restTemplate = restTemplate;
        this.auditService = auditService;
    }

    @Value("${azure.ad.tenant-id}")
    private String tenantId;

    @Value("${azure.ad.authentication-mode:CLIENT_CREDENTIALS}")
    private String authenticationMode;

    /**
     * generate SHA-256 hash of token for secure cache key
     * SECURITY FIX: replaced substring-based key (collision risk) with full SHA-256 hash
     */
    public static String getCacheKeyForToken(String token) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(StandardCharsets.UTF_8));
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) hexString.append('0');
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 should always be available
            throw new RuntimeException("SHA-256 algorithm not available", e);
        }
    }

    /**
     * validate jwt token and return enriched user/service principal information.
     * uses tokenValidationJwtDecoder which validates signature and issuer but not audience.
     * this allows validation of tokens for any service, not just IAM.
     *
     * CACHING STRATEGY:
     * - only successful validations are cached (unless = "#result == null || !#result.valid")
     * - prevents cache poisoning: transient failures (JWKS fetch, clock skew) won't extend outages
     * - failed validation during a 30-second glitch won't be cached for 5 minutes
     *
     * @param token jwt token to validate
     * @return validation response with enriched info
     */
    @Transactional(readOnly = true)
    @Cacheable(
            value = "tokenValidation",
            key = "T(com.iam.service.AuthService).getCacheKeyForToken(#token)",
            unless = "#result == null || !#result.valid"
    )
    public TokenValidationResponse validateToken(String token) {
        try {
            // check for empty or null token
            if (token == null || token.trim().isEmpty()) {
                log.warn("empty or null token provided");
                return TokenValidationResponse.builder()
                        .valid(false)
                        .error("token is required")
                        .build();
            }

            // validate jwt signature, issuer, expiration (but not audience)
            Jwt jwt = tokenValidationJwtDecoder.decode(token);
            
            log.debug("jwt token validated successfully");
            
            // check if this is a service principal or user token
            boolean isServicePrincipal = isServicePrincipal(jwt);
            
            if (isServicePrincipal) {
                return validateServicePrincipalToken(jwt);
            } else {
                return validateUserToken(jwt);
            }
            
        } catch (JwtException e) {
            log.error("jwt validation failed: {}", e.getMessage());
            return TokenValidationResponse.builder()
                    .valid(false)
                    .error("invalid token: " + e.getMessage())
                    .build();
        } catch (Exception e) {
            log.error("unexpected error during token validation: {}", e.getMessage(), e);
            return TokenValidationResponse.builder()
                    .valid(false)
                    .error("token validation error: " + e.getMessage())
                    .build();
        }
    }

    /**
     * get service principal access token from azure ad.
     * uses authentication mode from configuration (client credentials or managed identity).
     *
     * @param request token request with scope (and optional client credentials)
     * @return token response with access token
     */
    public TokenResponse getServicePrincipalToken(TokenRequest request) {
        String principalId = request.getClientId();

        try {
            TokenResponse response;
            if ("MANAGED_IDENTITY".equalsIgnoreCase(authenticationMode)) {
                log.info("using managed identity to get token for scope: {}", request.getScope());
                response = getTokenUsingManagedIdentity(request.getScope());
            } else {
                log.info("using client credentials to get token for scope: {}", request.getScope());
                response = getTokenUsingClientCredentials(request);
            }

            // audit log for successful authentication
            auditService.logAuthentication(
                    principalId,
                    "SERVICE_PRINCIPAL",
                    request.getScope(),
                    true,
                    null
            );

            log.info("service principal token issued successfully");
            return response;

        } catch (Exception e) {
            // audit log for failed authentication
            auditService.logAuthentication(
                    principalId,
                    "SERVICE_PRINCIPAL",
                    request.getScope(),
                    false,
                    e.getMessage()
            );

            throw e;
        }
    }

    /**
     * exchange user token for downstream service token using on-behalf-of flow.
     * performs comprehensive security checks before issuing token.
     *
     * security checks performed:
     * 1. validates user token is valid and not expired
     * 2. validates user token is a user token (not service principal)
     * 3. validates requesting service credentials
     * 4. validates scope format
     * 5. delegates to azure ad for obo token exchange
     *
     * azure ad performs additional checks:
     * - requesting service has permission to perform obo
     * - requesting service has permission to access downstream service
     * - user has consented to the permissions
     *
     * @param request obo token request with user token, client credentials, and scope
     * @return token response with new token scoped to downstream service
     */
    // TODO: Refactor to avoid holding DB transaction during external HTTP call
    // Current @Transactional is required for lazy-loading user.customer.subscriptionTier in validateToken()
    // Proper fix: Move DB queries to separate @Transactional method before HTTP call, or use JOIN FETCH
    @Transactional(readOnly = true)
    public TokenResponse getOnBehalfOfToken(OboTokenRequest request) {
        log.info("processing on-behalf-of token request for scope: {}", request.getScope());

        // security check 1: validate user token
        log.debug("validating user token");
        TokenValidationResponse validation = validateToken(request.getUserToken());

        if (!validation.getValid()) {
            log.error("user token validation failed: {}", validation.getError());
            throw new AuthenticationFailedException("invalid user token: " + validation.getError());
        }

        // security check 2: ensure token is a user token (not service principal)
        if (validation.getUser() == null) {
            log.error("obo flow requires user token, but service principal token was provided");
            throw new AuthenticationFailedException("obo flow requires user token, not service principal token");
        }

        log.info("user token validated successfully for user: {}", validation.getUser().getEmail());

        // security check 3: validate client credentials are provided
        if (request.getClientId() == null || request.getClientId().isEmpty()) {
            throw new IllegalArgumentException("client id is required for obo flow");
        }
        if (request.getClientSecret() == null || request.getClientSecret().isEmpty()) {
            throw new IllegalArgumentException("client secret is required for obo flow");
        }

        // security check 4: validate scope format
        if (!request.getScope().contains("api://") && !request.getScope().contains("https://")) {
            log.warn("scope format may be invalid: {}", request.getScope());
        }

        // perform obo token exchange with azure ad
        try {
            log.debug("requesting obo token from azure ad");

            // decode user token to check issuer (already validated by tokenValidationJwtDecoder)
            Jwt userJwt = tokenValidationJwtDecoder.decode(request.getUserToken());
            String issuer = userJwt.getIssuer() != null ? userJwt.getIssuer().toString() : null;

            // build token endpoint url based on issuer type
            // use exact match for CIAM issuer pattern instead of contains() for security
            // SECURITY: tenantId comes from @Value application config (line 88), not from token claims
            String tokenEndpoint;
            if (issuer != null && issuer.matches("https://[^/]+\\.ciamlogin\\.com/[^/]+/v2\\.0")) {
                // CIAM token - use ciamlogin.com endpoint
                tokenEndpoint = String.format(
                        "https://%s.ciamlogin.com/%s/oauth2/v2.0/token",
                        tenantId,
                        tenantId
                );
                log.debug("using ciam token endpoint: {}", tokenEndpoint);
            } else {
                // Standard Azure AD token - use login.microsoftonline.com endpoint
                tokenEndpoint = String.format(
                        "https://login.microsoftonline.com/%s/oauth2/v2.0/token",
                        tenantId
                );
                log.debug("using standard azure ad token endpoint: {}", tokenEndpoint);
            }

            // build request body for obo flow
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("client_id", request.getClientId());
            body.add("client_secret", request.getClientSecret());
            body.add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");
            body.add("assertion", request.getUserToken());
            body.add("scope", request.getScope());
            body.add("requested_token_use", request.getRequestedTokenUse());

            HttpEntity<MultiValueMap<String, String>> requestEntity = new HttpEntity<>(body, headers);

            // call azure ad token endpoint
            log.debug("calling azure ad obo endpoint for client: {}", request.getClientId());
            Map<String, Object> response = restTemplate.postForObject(
                    tokenEndpoint,
                    requestEntity,
                    Map.class
            );

            if (response == null) {
                throw new RuntimeException("no response from azure ad obo endpoint");
            }

            // check for error
            if (response.containsKey("error")) {
                String error = (String) response.get("error");
                String errorDescription = (String) response.get("error_description");
                log.error("azure ad obo error: {} - {}", error, errorDescription);

                // provide helpful error messages
                if ("invalid_grant".equals(error)) {
                    throw new RuntimeException("obo token exchange failed: " + errorDescription +
                        ". ensure requesting service has permission to perform obo and access downstream service");
                } else if ("unauthorized_client".equals(error)) {
                    throw new RuntimeException("requesting service is not authorized for obo flow: " + errorDescription);
                } else {
                    throw new RuntimeException("azure ad obo error: " + error + " - " + errorDescription);
                }
            }

            log.info("successfully obtained obo token for user: {}, scope: {}",
                validation.getUser().getEmail(), request.getScope());

            // build token response
            return TokenResponse.builder()
                    .accessToken((String) response.get("access_token"))
                    .tokenType((String) response.get("token_type"))
                    .expiresIn((Integer) response.get("expires_in"))
                    .scope((String) response.get("scope"))
                    .build();

        } catch (Exception e) {
            log.error("error during obo token exchange: {}", e.getMessage(), e);
            throw new RuntimeException("failed to obtain obo token: " + e.getMessage(), e);
        }
    }

    /**
     * get token using managed identity.
     * iam service uses its own managed identity to get token from azure ad.
     *
     * @param scope the scope to request
     * @return token response with access token
     */
    private TokenResponse getTokenUsingManagedIdentity(String scope) {
        try {
            log.debug("initializing default azure credential for managed identity");

            // use azure sdk with managed identity
            // in azure: uses managed identity
            // locally: falls back to azure cli, environment variables, etc.
            TokenCredential credential = new DefaultAzureCredentialBuilder().build();

            // request token with specified scope
            AccessToken token = credential.getToken(
                new TokenRequestContext().addScopes(scope)
            ).block();

            if (token == null) {
                throw new RuntimeException("failed to get token using managed identity - token is null");
            }

            log.debug("successfully obtained token using managed identity");

            return TokenResponse.builder()
                    .accessToken(token.getToken())
                    .tokenType("Bearer")
                    .expiresIn((int) Duration.between(Instant.now(), token.getExpiresAt()).getSeconds())
                    .scope(scope)
                    .build();

        } catch (Exception e) {
            log.error("failed to get token using managed identity: {}", e.getMessage(), e);
            throw new RuntimeException("failed to get token using managed identity: " + e.getMessage(), e);
        }
    }

    /**
     * get token using client credentials.
     * calls azure ad token endpoint with clientId and clientSecret.
     *
     * @param request token request with client credentials
     * @return token response with access token
     */
    private TokenResponse getTokenUsingClientCredentials(TokenRequest request) {
        // validate client credentials are provided
        if (request.getClientId() == null || request.getClientId().isEmpty()) {
            throw new IllegalArgumentException(
                "clientId is required when using CLIENT_CREDENTIALS authentication mode"
            );
        }
        if (request.getClientSecret() == null || request.getClientSecret().isEmpty()) {
            throw new IllegalArgumentException(
                "clientSecret is required when using CLIENT_CREDENTIALS authentication mode"
            );
        }

        try {
            log.debug("requesting token from azure ad for scope: {}", request.getScope());

            // build token endpoint url
            String tokenEndpoint = String.format(
                    "https://login.microsoftonline.com/%s/oauth2/v2.0/token",
                    tenantId
            );

            // build request body
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);

            MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
            body.add("client_id", request.getClientId());
            body.add("client_secret", request.getClientSecret());
            body.add("scope", request.getScope());
            body.add("grant_type", "client_credentials");

            HttpEntity<MultiValueMap<String, String>> requestEntity = new HttpEntity<>(body, headers);

            // call azure ad token endpoint
            Map<String, Object> response = restTemplate.postForObject(
                    tokenEndpoint,
                    requestEntity,
                    Map.class
            );

            if (response == null) {
                throw new RuntimeException("no response from azure ad token endpoint");
            }

            // check for error
            if (response.containsKey("error")) {
                String error = (String) response.get("error");
                String errorDescription = (String) response.get("error_description");

                // throw authentication failed exception for invalid credentials
                if ("unauthorized_client".equals(error) || "invalid_client".equals(error)) {
                    throw new AuthenticationFailedException("invalid client credentials: " + errorDescription);
                }

                throw new RuntimeException("azure ad error: " + error + " - " + errorDescription);
            }

            log.debug("successfully obtained token using client credentials");

            // build token response
            return TokenResponse.builder()
                    .accessToken((String) response.get("access_token"))
                    .tokenType((String) response.get("token_type"))
                    .expiresIn((Integer) response.get("expires_in"))
                    .scope((String) response.get("scope"))
                    .build();

        } catch (AuthenticationFailedException e) {
            // re-throw authentication failed exception
            throw e;
        } catch (HttpClientErrorException e) {
            log.error("http error from azure ad: {} - {}", e.getStatusCode(), e.getMessage());

            // parse error response from azure ad
            try {
                String responseBody = e.getResponseBodyAsString();
                ObjectMapper mapper = new ObjectMapper();
                Map<String, Object> errorResponse = mapper.readValue(responseBody, Map.class);

                if (errorResponse.containsKey("error")) {
                    String error = (String) errorResponse.get("error");
                    String errorDescription = (String) errorResponse.get("error_description");

                    // throw authentication failed exception for invalid credentials
                    if ("unauthorized_client".equals(error) || "invalid_client".equals(error)) {
                        throw new AuthenticationFailedException("invalid client credentials: " + errorDescription);
                    }
                }
            } catch (AuthenticationFailedException ex) {
                throw ex;
            } catch (Exception ex) {
                log.warn("failed to parse error response: {}", ex.getMessage());
            }

            // check if it's a 401 or 400 unauthorized response
            if (e.getStatusCode().is4xxClientError()) {
                throw new AuthenticationFailedException("invalid client credentials", e);
            }

            throw new RuntimeException("failed to get service principal token: " + e.getMessage(), e);
        } catch (Exception e) {
            log.error("failed to get service principal token: {}", e.getMessage(), e);
            throw new RuntimeException("failed to get service principal token: " + e.getMessage(), e);
        }
    }

    /**
     * validate user token and return enriched user information.
     */
    private TokenValidationResponse validateUserToken(Jwt jwt) {
        // extract user info from jwt
        String email = jwt.getClaimAsString("preferred_username");
        if (email == null || email.isEmpty()) {
            email = jwt.getClaimAsString("upn");
        }
        if (email == null || email.isEmpty()) {
            email = jwt.getClaimAsString("email");
        }

        String objectId = jwt.getClaimAsString("oid");
        String displayName = jwt.getClaimAsString("name");

        // normalize email to lowercase
        if (email != null) {
            email = email.toLowerCase();
        }

        log.debug("validating user token for email: {}, objectId: {}", email, objectId);

        // get user from database by identity provider object id
        User user = null;
        if (objectId != null) {
            try {
                UUID identityProviderObjectId = UUID.fromString(objectId);
                user = userRepository.findByIdentityProviderObjectId(identityProviderObjectId).orElse(null);
            } catch (IllegalArgumentException e) {
                log.warn("invalid objectId format: {}", objectId);
            }
        }

        // extract tenant id from jwt extension attribute
        // REQUIREMENT: All user tokens MUST contain extn.customerId claim
        // No fallback to Graph API or database (performance + security)
        UUID tenantId = extractTenantId(jwt);

        if (tenantId == null) {
            log.warn("User token missing tenantId - user not properly onboarded. oid={}, email={}", objectId, email);
            // Return invalid token response instead of throwing exception
            // This allows the client to handle the error gracefully
            return TokenValidationResponse.builder()
                    .valid(false)
                    .error("User missing tenantId. Please contact support to complete user onboarding.")
                    .build();
        }

        // extract roles from jwt
        List<String> roles = extractRoles(jwt);

        // safely extract subscription tier (avoiding lazy-loading issues)
        String subscriptionTier = null;
        if (user != null) {
            try {
                // attempt to access customer only if within transaction context
                if (user.getCustomer() != null) {
                    subscriptionTier = user.getCustomer().getSubscriptionTier();
                }
            } catch (Exception e) {
                // ignore lazy-loading exceptions - subscription tier is optional for token validation
                log.debug("could not load customer subscription tier (lazy-loading): {}", e.getMessage());
            }
        }

        // build user info
        TokenValidationResponse.UserInfo userInfo = TokenValidationResponse.UserInfo.builder()
                .id(objectId)
                .databaseId(user != null ? user.getUserId().toString() : null)
                .email(email)
                .displayName(displayName)
                .customerId(tenantId != null ? tenantId.toString() : null)
                .roles(roles)
                .permissions(roles) // for now, roles = permissions
                .subscriptionTier(subscriptionTier)
                .accountEnabled(user != null ? user.getAccountEnabled() : true)
                .build();

        return TokenValidationResponse.builder()
                .valid(true)
                .tokenType("User")
                .user(userInfo)
                .build();
    }

    /**
     * validate service principal token and return service principal information.
     */
    private TokenValidationResponse validateServicePrincipalToken(Jwt jwt) {
        String objectId = jwt.getClaimAsString("oid");
        String appId = jwt.getClaimAsString("appid");
        String appDisplayName = jwt.getClaimAsString("app_displayname");

        log.debug("validating service principal token for app: {}", appDisplayName);

        // extract roles from jwt
        List<String> roles = extractRoles(jwt);

        // build service principal info
        TokenValidationResponse.ServicePrincipalInfo spInfo = TokenValidationResponse.ServicePrincipalInfo.builder()
                .id(objectId)
                .clientId(appId)
                .displayName(appDisplayName)
                .roles(roles)
                .build();

        return TokenValidationResponse.builder()
                .valid(true)
                .tokenType("ServicePrincipal")
                .servicePrincipal(spInfo)
                .build();
    }

    /**
     * check if jwt token is from service principal.
     */
    private boolean isServicePrincipal(Jwt jwt) {
        String oid = jwt.getClaimAsString("oid");
        String preferredUsername = jwt.getClaimAsString("preferred_username");
        String upn = jwt.getClaimAsString("upn");
        
        return oid != null && preferredUsername == null && upn == null;
    }

    /**
     * extract tenant id from jwt extension attribute.
     * NOTE: Only available for user tokens, not service principal tokens
     */
    private UUID extractTenantId(Jwt jwt) {
        // try optional claims format first (configured via Azure AD optional claims)
        String tenantIdStr = jwt.getClaimAsString("extn.customerId");

        // fallback to tenantId extension attribute
        if (tenantIdStr == null || tenantIdStr.isEmpty()) {
            tenantIdStr = jwt.getClaimAsString("extension_bca3e3f4473a49da96316e7b3aba7b4a_tenantId");
        }

        // fallback to customerId for backwards compatibility
        if (tenantIdStr == null || tenantIdStr.isEmpty()) {
            tenantIdStr = jwt.getClaimAsString("extension_bca3e3f4473a49da96316e7b3aba7b4a_customerId");
        }

        if (tenantIdStr != null && !tenantIdStr.isEmpty()) {
            try {
                return UUID.fromString(tenantIdStr);
            } catch (IllegalArgumentException e) {
                log.warn("invalid tenantId in jwt: {}", tenantIdStr);
            }
        }

        return null;
    }

    /**
     * query graph api to get user's tenant id from extension attribute.
     * this is used when the tenant id is not present in the jwt token (e.g., for ciam users).
     *
     * @param objectId azure ad object id
     * @return tenant id or null if not found
     */
    private UUID queryGraphApiForTenantId(String objectId) {
        try {
            log.debug("querying graph api for tenant id using oid: {}", objectId);

            UserResponse graphUser = userGraphService.getUserById(objectId);

            if (graphUser != null && graphUser.getExtensionAttributes() != null) {
                // extension mapper maps customerId to tenantId
                String tenantIdStr = graphUser.getExtensionAttributes().get("tenantId");

                if (tenantIdStr != null && !tenantIdStr.isEmpty()) {
                    try {
                        UUID tenantId = UUID.fromString(tenantIdStr);
                        log.info("retrieved tenant id from graph api for user {}: {}", objectId, tenantId);
                        return tenantId;
                    } catch (IllegalArgumentException e) {
                        log.warn("invalid tenantId format from graph api: {}", tenantIdStr);
                    }
                }
            }

            log.warn("tenant id not found in graph api extension attributes for user: {}", objectId);
            return null;

        } catch (Exception e) {
            log.error("error querying graph api for tenant id for user {}: {}", objectId, e.getMessage());
            return null;
        }
    }

    /**
     * extract roles from jwt token.
     */
    private List<String> extractRoles(Jwt jwt) {
        // try 'roles' claim
        List<String> rolesClaim = jwt.getClaimAsStringList("roles");
        if (rolesClaim != null && !rolesClaim.isEmpty()) {
            return rolesClaim;
        }
        
        // try 'scp' claim (azure ad scopes)
        String scpClaim = jwt.getClaimAsString("scp");
        if (scpClaim != null && !scpClaim.isEmpty()) {
            return Arrays.asList(scpClaim.split(" "));
        }
        
        return List.of();
    }
}


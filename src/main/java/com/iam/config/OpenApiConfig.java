/**
 * qcell
 * openapi/swagger configuration for automatic api documentation generation
 */
package com.iam.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import io.swagger.v3.oas.models.Components;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * configuration for springdoc-openapi automatic api documentation generation.
 * generates openapi 3.0 specification from spring boot controllers and dtos.
 * 
 * access points:
 * - swagger ui: /api/swagger-ui.html
 * - openapi json: /api/api-docs
 * - openapi yaml: /api/api-docs.yaml
 * 
 * @since 1.0.0
 */
@Configuration
public class OpenApiConfig {

    @Value("${spring.application.name:iam}")
    private String applicationName;

    /**
     * configures openapi specification with api metadata and security schemes.
     * 
     * @return configured openapi object
     */
    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("QCell IAM Service API")
                        .version("1.0.3")
                        .description("""
                                identity and access management service for qcell helios platform.
                                provides authentication, authorization, customer management, and user management capabilities.
                                
                                **authentication**: all endpoints except /auth/token require bearer jwt token in authorization header.
                                
                                **authorization**: endpoints are protected by role-based access control (rbac).
                                required roles are documented in each endpoint description.
                                
                                **tenant isolation**: multi-tenant architecture with automatic tenant isolation for user tokens.
                                service principal tokens require explicit tenantId parameter.
                                """)
                        .contact(new Contact()
                                .name("QCell IAM Team")
                                .email("support@qcell.com")))
                .servers(List.of(
                        new Server()
                                .url("https://helios-dev-apim.azure-api.net/iam/v1")
                                .description("development environment (via apim)"),
                        new Server()
                                .url("http://localhost:8080/api")
                                .description("local development")))
                .components(new Components()
                        .addSecuritySchemes("BearerAuth", new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("jwt token obtained from azure ad or /auth/token endpoint")))
                .addSecurityItem(new SecurityRequirement().addList("BearerAuth"));
    }
}


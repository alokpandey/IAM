package com.iam.controller;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * qcell
 * temporary controller to run database seed scripts
 * only available in non-production profiles
 * WARNING: This endpoint is NOT secured - only use in development
 */
@Slf4j
@RestController
@RequestMapping("/public/seed")
@RequiredArgsConstructor
@Profile("!prod")
public class SeedController {

    private final JdbcTemplate jdbcTemplate;

    @PostMapping("/list-users")
    public ResponseEntity<Map<String, Object>> listUsers() {
        Map<String, Object> response = new HashMap<>();

        try {
            String sql = "SELECT TOP 10 Email, TenantId FROM security.Users WHERE IsDeleted = 0";
            var users = jdbcTemplate.query(sql, (rs, rowNum) -> {
                Map<String, String> user = new HashMap<>();
                user.put("email", rs.getString("Email"));
                user.put("tenantId", rs.getString("TenantId"));
                return user;
            });

            response.put("success", true);
            response.put("users", users);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error listing users", e);
            response.put("success", false);
            response.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }

    @PostMapping("/hierarchical-rbac")
    public ResponseEntity<Map<String, Object>> seedHierarchicalRbac(
            @RequestParam(required = false) String tenantId,
            @RequestParam(defaultValue = "false") boolean deleteExistingRoles) {
        log.info("Starting hierarchical RBAC seeding via REST endpoint...");

        Map<String, Object> response = new HashMap<>();

        try {
            // validate and get tenant id
            UUID tenantUuid;
            if (tenantId != null && !tenantId.isEmpty()) {
                try {
                    tenantUuid = UUID.fromString(tenantId);
                    log.info("Using provided TenantId: {}", tenantUuid);
                } catch (IllegalArgumentException e) {
                    response.put("success", false);
                    response.put("error", "Invalid TenantId format. Must be a valid UUID.");
                    return ResponseEntity.badRequest().body(response);
                }
            } else {
                // get first available tenant
                tenantUuid = getFirstAvailableTenantId();
                if (tenantUuid == null) {
                    response.put("success", false);
                    response.put("error", "No tenants found in database. Please provide a tenantId parameter or create a tenant first.");
                    return ResponseEntity.badRequest().body(response);
                }
                log.info("Using first available TenantId: {}", tenantUuid);
            }

            response.put("tenantId", tenantUuid.toString());

            // create resource hierarchy
            int resourceCount = createResourceHierarchy(tenantUuid, deleteExistingRoles);

            response.put("success", true);
            response.put("resourcesCreated", resourceCount);
            response.put("deletedExistingRoles", deleteExistingRoles);
            response.put("message", "Hierarchical RBAC seeding completed successfully");

            log.info("Hierarchical RBAC seeding completed: {} resources created", resourceCount);

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            log.error("Error during hierarchical RBAC seeding", e);
            response.put("success", false);
            response.put("error", e.getMessage());
            return ResponseEntity.internalServerError().body(response);
        }
    }
    
    /**
     * Get the first available tenant ID from the database.
     * This is used when no specific tenant ID is provided.
     */
    private UUID getFirstAvailableTenantId() {
        String sql = "SELECT TOP 1 TenantId FROM security.Users WHERE IsDeleted = 0 ORDER BY CreatedAtUTC DESC";

        return jdbcTemplate.query(sql, rs -> {
            if (rs.next()) {
                String tenantIdStr = rs.getString("TenantId");
                log.info("Found TenantId: {}", tenantIdStr);
                return UUID.fromString(tenantIdStr);
            }
            log.warn("No tenants found in database");
            return null;
        });
    }
    
    /**
     * Create resource hierarchy for the given tenant.
     *
     * @param tenantId The tenant ID to create resources for
     * @param deleteExistingRoles If true, deletes existing system roles before creating new ones.
     *                           WARNING: This will break existing role assignments!
     * @return Number of resources created
     */
    private int createResourceHierarchy(UUID tenantId, boolean deleteExistingRoles) {
        String createdBy = "SYSTEM_SEED";

        // optionally clean up existing system roles
        if (deleteExistingRoles) {
            log.warn("DESTRUCTIVE OPERATION: Deleting existing system roles and permissions!");
            jdbcTemplate.update("DELETE FROM security.RolePermissions WHERE RoleId IN (SELECT RoleId FROM security.Roles WHERE IsSystemRole = 1)");
            jdbcTemplate.update("DELETE FROM security.Roles WHERE IsSystemRole = 1");
            log.info("Deleted existing system roles and permissions");
        } else {
            log.info("Skipping deletion of existing system roles (deleteExistingRoles=false)");
        }
        
        // generate resource IDs
        UUID orgId = UUID.randomUUID();
        UUID countryUS = UUID.randomUUID();
        UUID countryDE = UUID.randomUUID();
        UUID countrySG = UUID.randomUUID();
        UUID regionDFW = UUID.randomUUID();
        UUID regionFRA = UUID.randomUUID();
        UUID regionSIN = UUID.randomUUID();
        UUID siteDFW01 = UUID.randomUUID();
        UUID siteDFW02 = UUID.randomUUID();
        UUID siteFRA01 = UUID.randomUUID();
        UUID siteSIN01 = UUID.randomUUID();
        
        String insertSql = "INSERT INTO security.ResourceHierarchy " +
            "(ResourceId, TenantId, ParentResourceId, ResourceType, ResourceName, Description, " +
            "Metadata, HierarchyPath, HierarchyLevel, IsActive, IsDeleted, " +
            "CreatedAtUTC, CreatedBy, UpdatedAtUTC, UpdatedBy) " +
            "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 1, 0, GETUTCDATE(), ?, GETUTCDATE(), ?)";
        
        int count = 0;
        
        // level 0: organization
        jdbcTemplate.update(insertSql,
            orgId, tenantId, null, "ORGANIZATION", "QCell Energy",
            "QCell Energy - Global Data Center Operations",
            "{\"type\":\"organization\",\"industry\":\"data-center\",\"founded\":\"2020\"}",
            "/" + orgId, 0, createdBy, createdBy);
        count++;
        
        // level 1: countries
        jdbcTemplate.update(insertSql,
            countryUS, tenantId, orgId, "COUNTRY", "US",
            "United States Operations",
            "{\"countryCode\":\"US\",\"timezone\":\"America/Chicago\",\"currency\":\"USD\"}",
            "/" + orgId + "/" + countryUS, 1, createdBy, createdBy);
        count++;
        
        jdbcTemplate.update(insertSql,
            countryDE, tenantId, orgId, "COUNTRY", "DE",
            "Germany Operations",
            "{\"countryCode\":\"DE\",\"timezone\":\"Europe/Berlin\",\"currency\":\"EUR\"}",
            "/" + orgId + "/" + countryDE, 1, createdBy, createdBy);
        count++;
        
        jdbcTemplate.update(insertSql,
            countrySG, tenantId, orgId, "COUNTRY", "SG",
            "Singapore Operations",
            "{\"countryCode\":\"SG\",\"timezone\":\"Asia/Singapore\",\"currency\":\"SGD\"}",
            "/" + orgId + "/" + countrySG, 1, createdBy, createdBy);
        count++;
        
        log.info("Created organization and countries");
        
        // level 2: regions
        jdbcTemplate.update(insertSql,
            regionDFW, tenantId, countryUS, "REGION", "DFW",
            "Dallas-Fort Worth Region",
            "{\"city\":\"Dallas\",\"state\":\"Texas\",\"capacity\":\"50MW\"}",
            "/" + orgId + "/" + countryUS + "/" + regionDFW, 2, createdBy, createdBy);
        count++;
        
        jdbcTemplate.update(insertSql,
            regionFRA, tenantId, countryDE, "REGION", "FRA",
            "Frankfurt Region",
            "{\"city\":\"Frankfurt\",\"state\":\"Hesse\",\"capacity\":\"40MW\"}",
            "/" + orgId + "/" + countryDE + "/" + regionFRA, 2, createdBy, createdBy);
        count++;
        
        jdbcTemplate.update(insertSql,
            regionSIN, tenantId, countrySG, "REGION", "SIN",
            "Singapore Region",
            "{\"city\":\"Singapore\",\"capacity\":\"35MW\"}",
            "/" + orgId + "/" + countrySG + "/" + regionSIN, 2, createdBy, createdBy);
        count++;
        
        log.info("Created regions");

        // level 3: sites
        jdbcTemplate.update(insertSql,
            siteDFW01, tenantId, regionDFW, "SITE", "DFW-01",
            "Dallas Data Center 01",
            "{\"address\":\"123 Tech Blvd, Dallas, TX\",\"sqft\":\"100000\",\"racks\":\"500\"}",
            "/" + orgId + "/" + countryUS + "/" + regionDFW + "/" + siteDFW01, 3, createdBy, createdBy);
        count++;

        jdbcTemplate.update(insertSql,
            siteDFW02, tenantId, regionDFW, "SITE", "DFW-02",
            "Dallas Data Center 02",
            "{\"address\":\"456 Innovation Dr, Fort Worth, TX\",\"sqft\":\"120000\",\"racks\":\"600\"}",
            "/" + orgId + "/" + countryUS + "/" + regionDFW + "/" + siteDFW02, 3, createdBy, createdBy);
        count++;

        jdbcTemplate.update(insertSql,
            siteFRA01, tenantId, regionFRA, "SITE", "FRA-01",
            "Frankfurt Data Center 01",
            "{\"address\":\"789 Europa Strasse, Frankfurt\",\"sqft\":\"90000\",\"racks\":\"450\"}",
            "/" + orgId + "/" + countryDE + "/" + regionFRA + "/" + siteFRA01, 3, createdBy, createdBy);
        count++;

        jdbcTemplate.update(insertSql,
            siteSIN01, tenantId, regionSIN, "SITE", "SIN-01",
            "Singapore Data Center 01",
            "{\"address\":\"321 Marina Bay, Singapore\",\"sqft\":\"85000\",\"racks\":\"400\"}",
            "/" + orgId + "/" + countrySG + "/" + regionSIN + "/" + siteSIN01, 3, createdBy, createdBy);
        count++;

        log.info("Created sites");

        // level 4: devices
        UUID deviceDFW01UPS = UUID.randomUUID();
        UUID deviceDFW01PDU = UUID.randomUUID();
        UUID deviceDFW02Chiller = UUID.randomUUID();
        UUID deviceDFW02CRAC = UUID.randomUUID();
        UUID deviceFRA01PDU = UUID.randomUUID();
        UUID deviceFRA01UPS = UUID.randomUUID();
        UUID deviceSIN01CRAC = UUID.randomUUID();
        UUID deviceSIN01Chiller = UUID.randomUUID();

        // DFW-01 devices
        jdbcTemplate.update(insertSql,
            deviceDFW01UPS, tenantId, siteDFW01, "DEVICE", "UPS-01",
            "Uninterruptible Power Supply 01",
            "{\"deviceType\":\"UPS\",\"manufacturer\":\"APC\",\"model\":\"Smart-UPS 5000\",\"capacity\":\"5000VA\"}",
            "/" + orgId + "/" + countryUS + "/" + regionDFW + "/" + siteDFW01 + "/" + deviceDFW01UPS, 4, createdBy, createdBy);
        count++;

        jdbcTemplate.update(insertSql,
            deviceDFW01PDU, tenantId, siteDFW01, "DEVICE", "PDU-01",
            "Power Distribution Unit 01",
            "{\"deviceType\":\"PDU\",\"manufacturer\":\"Raritan\",\"model\":\"PX3-5190\",\"outlets\":\"48\"}",
            "/" + orgId + "/" + countryUS + "/" + regionDFW + "/" + siteDFW01 + "/" + deviceDFW01PDU, 4, createdBy, createdBy);
        count++;

        // DFW-02 devices
        jdbcTemplate.update(insertSql,
            deviceDFW02Chiller, tenantId, siteDFW02, "DEVICE", "Chiller-01",
            "Chiller Unit 01",
            "{\"deviceType\":\"CHILLER\",\"manufacturer\":\"Carrier\",\"model\":\"30XA-1002\",\"capacity\":\"1000tons\"}",
            "/" + orgId + "/" + countryUS + "/" + regionDFW + "/" + siteDFW02 + "/" + deviceDFW02Chiller, 4, createdBy, createdBy);
        count++;

        jdbcTemplate.update(insertSql,
            deviceDFW02CRAC, tenantId, siteDFW02, "DEVICE", "CRAC-01",
            "Computer Room Air Conditioner 01",
            "{\"deviceType\":\"CRAC\",\"manufacturer\":\"Liebert\",\"model\":\"DS-600\",\"capacity\":\"600kW\"}",
            "/" + orgId + "/" + countryUS + "/" + regionDFW + "/" + siteDFW02 + "/" + deviceDFW02CRAC, 4, createdBy, createdBy);
        count++;

        // FRA-01 devices
        jdbcTemplate.update(insertSql,
            deviceFRA01PDU, tenantId, siteFRA01, "DEVICE", "PDU-01",
            "Power Distribution Unit 01",
            "{\"deviceType\":\"PDU\",\"manufacturer\":\"Raritan\",\"model\":\"PX3-5190\",\"outlets\":\"48\"}",
            "/" + orgId + "/" + countryDE + "/" + regionFRA + "/" + siteFRA01 + "/" + deviceFRA01PDU, 4, createdBy, createdBy);
        count++;

        jdbcTemplate.update(insertSql,
            deviceFRA01UPS, tenantId, siteFRA01, "DEVICE", "UPS-01",
            "Uninterruptible Power Supply 01",
            "{\"deviceType\":\"UPS\",\"manufacturer\":\"Eaton\",\"model\":\"9395-550\",\"capacity\":\"550kVA\"}",
            "/" + orgId + "/" + countryDE + "/" + regionFRA + "/" + siteFRA01 + "/" + deviceFRA01UPS, 4, createdBy, createdBy);
        count++;

        // SIN-01 devices
        jdbcTemplate.update(insertSql,
            deviceSIN01CRAC, tenantId, siteSIN01, "DEVICE", "CRAC-01",
            "Computer Room Air Conditioner 01",
            "{\"deviceType\":\"CRAC\",\"manufacturer\":\"Stulz\",\"model\":\"CyberAir-3\",\"capacity\":\"500kW\"}",
            "/" + orgId + "/" + countrySG + "/" + regionSIN + "/" + siteSIN01 + "/" + deviceSIN01CRAC, 4, createdBy, createdBy);
        count++;

        jdbcTemplate.update(insertSql,
            deviceSIN01Chiller, tenantId, siteSIN01, "DEVICE", "Chiller-01",
            "Chiller Unit 01",
            "{\"deviceType\":\"CHILLER\",\"manufacturer\":\"Trane\",\"model\":\"RTAC-850\",\"capacity\":\"850tons\"}",
            "/" + orgId + "/" + countrySG + "/" + regionSIN + "/" + siteSIN01 + "/" + deviceSIN01Chiller, 4, createdBy, createdBy);
        count++;

        log.info("Created devices");

        return count;
    }
}


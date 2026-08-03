/**
 * qcell
 * caching configuration for performance optimization
 */
package com.iam.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * configuration for application-level caching.
 * uses caffeine cache for high-performance in-memory caching.
 * 
 * caches:
 * - tokenValidation: caches token validation results (5 min TTL)
 * - users: caches user profile data (5 min TTL)
 * - permissions: caches user permissions (5 min TTL)
 * 
 * @since 1.0.0
 */
@Configuration
@EnableCaching
@Slf4j
public class CacheConfig {

    /**
     * configure caffeine cache manager with multiple caches.
     * 
     * @return cache manager instance
     */
    @Bean
    public CacheManager cacheManager() {
        log.info("configuring caffeine cache manager");
        
        CaffeineCacheManager cacheManager = new CaffeineCacheManager(
                "tokenValidation",
                "users",
                "permissions"
        );
        
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .maximumSize(10000)
                .recordStats());
        
        log.info("cache manager configured with 5 minute TTL and 10000 max entries");
        
        return cacheManager;
    }
}


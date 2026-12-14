package com.bank.issuerservices.authz.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Configures short-TTL in-memory Caffeine caching for EEMS JSON responses.
 */
@Configuration
public class CacheConfig {

    public static final String EEMS_CACHE = "eemsEntitlements";

    @Bean
    public CacheManager cacheManager(EntitlementProperties properties) {
        CaffeineCacheManager manager = new CaffeineCacheManager(EEMS_CACHE);
        manager.setCaffeine(
                Caffeine.newBuilder()
                        .expireAfterWrite(Duration.ofSeconds(properties.eems().cacheTtlSeconds()))
                        .maximumSize(10_000)
                        .recordStats()
        );
        return manager;
    }
}

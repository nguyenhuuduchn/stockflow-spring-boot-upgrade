package com.example.stockflow.autoconfigure;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Registered ONLY through META-INF/spring.factories (upgrade trap #6); Boot's
 * AutoConfigurationExcludeFilter keeps component scanning from picking it up.
 */
@Configuration
@ConditionalOnProperty("app.audit.enabled")
public class AuditAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public AuditLogger auditLogger() {
        return new AuditLogger();
    }
}

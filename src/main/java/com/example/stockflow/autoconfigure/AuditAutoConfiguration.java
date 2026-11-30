package com.example.stockflow.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/**
 * Registered through META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports.
 * {@code @AutoConfiguration} also keeps component scanning from picking it up as a regular configuration.
 */
@AutoConfiguration
@ConditionalOnProperty("app.audit.enabled")
public class AuditAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public AuditLogger auditLogger() {
        return new AuditLogger();
    }
}

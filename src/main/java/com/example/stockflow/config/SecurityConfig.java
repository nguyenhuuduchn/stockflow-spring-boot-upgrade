package com.example.stockflow.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

/** Component-based Spring Security 6 configuration (no WebSecurityConfigurerAdapter). */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String USER = "USER";
    private static final String ADMIN = "ADMIN";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.ignoringRequestMatchers("/api/**"))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/products/**").hasRole(USER)
                        .requestMatchers(HttpMethod.POST, "/api/products/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.PUT, "/api/products/**").hasRole(ADMIN)
                        .requestMatchers(HttpMethod.GET, "/api/warehouses/**").hasRole(USER)
                        .requestMatchers("/api/stock/**").hasRole(ADMIN)
                        .requestMatchers("/api/sales-orders/**").hasRole(USER)
                        .requestMatchers("/api/purchase-orders/**").hasRole(ADMIN)
                        .requestMatchers("/api/admin/**").hasRole(ADMIN)
                        .anyRequest().authenticated())
                .httpBasic(Customizer.withDefaults());
        return http.build();
    }

    @Bean
    public InMemoryUserDetailsManager userDetailsService() {
        return new InMemoryUserDetailsManager(
                User.withUsername("user").password("{noop}user").roles(USER).build(),
                User.withUsername("admin").password("{noop}admin").roles(USER, ADMIN).build());
    }
}

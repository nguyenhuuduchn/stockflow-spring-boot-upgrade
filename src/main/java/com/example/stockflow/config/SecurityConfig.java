package com.example.stockflow.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configuration.WebSecurityConfigurerAdapter;

/** WebSecurityConfigurerAdapter + antMatchers + authorizeRequests on purpose (upgrade trap #3). */
@Configuration
@EnableWebSecurity
public class SecurityConfig extends WebSecurityConfigurerAdapter {

    private static final String USER = "USER";
    private static final String ADMIN = "ADMIN";

    @Override
    protected void configure(HttpSecurity http) throws Exception {
        http
                .csrf().ignoringAntMatchers("/api/**")
                .and()
                .authorizeRequests()
                .antMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                .antMatchers("/actuator/health", "/actuator/health/**").permitAll()
                .antMatchers(HttpMethod.GET, "/api/products/**").hasRole(USER)
                .antMatchers(HttpMethod.POST, "/api/products/**").hasRole(ADMIN)
                .antMatchers(HttpMethod.PUT, "/api/products/**").hasRole(ADMIN)
                .antMatchers(HttpMethod.GET, "/api/warehouses/**").hasRole(USER)
                .antMatchers("/api/stock/**").hasRole(ADMIN)
                .antMatchers("/api/sales-orders/**").hasRole(USER)
                .antMatchers("/api/purchase-orders/**").hasRole(ADMIN)
                .antMatchers("/api/admin/**").hasRole(ADMIN)
                .anyRequest().authenticated()
                .and()
                .httpBasic();
    }

    @Override
    protected void configure(AuthenticationManagerBuilder auth) throws Exception {
        auth.inMemoryAuthentication()
                .withUser("user").password("{noop}user").roles(USER)
                .and()
                .withUser("admin").password("{noop}admin").roles(USER, ADMIN);
    }
}

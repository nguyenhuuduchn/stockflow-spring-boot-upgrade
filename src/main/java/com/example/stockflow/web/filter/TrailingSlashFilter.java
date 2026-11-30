package com.example.stockflow.web.filter;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.UrlHandlerFilter;

import java.io.IOException;

/**
 * Keeps "/api/products/" working like "/api/products": Spring Framework 6 no longer matches a trailing slash.
 * Runs before Spring Security so the security rules see the same, normalized path.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class TrailingSlashFilter implements Filter {

    private final UrlHandlerFilter delegate = UrlHandlerFilter
            .trailingSlashHandler("/api/**").wrapRequest()
            .build();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        delegate.doFilter(request, response, chain);
    }
}

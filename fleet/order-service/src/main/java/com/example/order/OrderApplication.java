package com.example.order;

import com.example.audit.AuditLogger;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class OrderApplication {
    private final StringRedisTemplate redis;
    private final AuditLogger audit;

    OrderApplication(StringRedisTemplate redis, AuditLogger audit) {
        this.redis = redis;
        this.audit = audit;
    }

    @GetMapping("/api/orders/{id}/status")
    String status(@PathVariable String id) {
        audit.record("order status " + id);
        String s = redis.opsForValue().get("order:" + id);
        return s == null ? "UNKNOWN" : s;
    }

    public static void main(String[] args) {
        SpringApplication.run(OrderApplication.class, args);
    }
}

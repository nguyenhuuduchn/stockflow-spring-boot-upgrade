package com.example.report;

import com.example.audit.AuditLogger;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@SpringBootApplication
@RestController
public class ReportApplication {
    private final AuditLogger audit;

    ReportApplication(AuditLogger audit) {
        this.audit = audit;
    }

    @GetMapping("/api/reports/daily")
    String daily() {
        audit.record("daily report");
        return "ok";
    }

    public static void main(String[] args) {
        SpringApplication.run(ReportApplication.class, args);
    }
}

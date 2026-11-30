package com.example.stockflow.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Immutable "app.*" properties, bound through the single constructor (no @ConstructorBinding needed). */
@Getter
@ConfigurationProperties("app")
public class AppProperties {

    private final Supplier supplier;
    private final Report report;

    public AppProperties(@DefaultValue Supplier supplier, @DefaultValue Report report) {
        this.supplier = supplier;
        this.report = report;
    }

    @Getter
    public static class Supplier {

        private final String baseUrl;
        /** Applied to the HTTP client through spring.http.clients.* in application.yml. */
        private final int timeoutMs;

        public Supplier(@DefaultValue("http://localhost:8089") String baseUrl,
                        @DefaultValue("2000") int timeoutMs) {
            this.baseUrl = baseUrl;
            this.timeoutMs = timeoutMs;
        }
    }

    @Getter
    public static class Report {

        private final String cron;
        private final String outputDir;

        public Report(@DefaultValue("0 0 2 * * *") String cron,
                      @DefaultValue("reports") String outputDir) {
            this.cron = cron;
            this.outputDir = outputDir;
        }
    }
}

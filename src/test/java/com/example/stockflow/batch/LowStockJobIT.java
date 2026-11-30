package com.example.stockflow.batch;

import org.junit.jupiter.api.Test;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.test.JobOperatorTestUtils;
import org.springframework.batch.test.context.SpringBatchTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.kafka.core.KafkaAdmin;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBatchTest
@SpringBootTest(properties = {
        "app.report.output-dir=target/test-reports",
        "spring.kafka.listener.auto-startup=false"
})
@Testcontainers
class LowStockJobIT {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:15");

    @DynamicPropertySource
    static void datasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    /** No broker is needed for the batch job; keeps KafkaAdmin from trying to create topics. */
    @MockitoBean
    private KafkaAdmin kafkaAdmin;

    @Autowired
    private JobOperatorTestUtils jobOperatorTestUtils;

    @Test
    void writesLowStockCsv() throws Exception {
        Path report = Paths.get("target/test-reports/low-stock-2026-01-15.csv");
        Files.deleteIfExists(report);

        JobExecution execution = jobOperatorTestUtils.startJob(new JobParametersBuilder()
                .addString("date", "2026-01-15")
                .toJobParameters());

        assertThat(execution.getStatus()).isEqualTo(BatchStatus.COMPLETED);
        List<String> lines = Files.readAllLines(report, StandardCharsets.UTF_8);
        assertThat(lines).hasSize(10);
        assertThat(lines.get(0)).isEqualTo("warehouseCode,sku,productName,quantity,reorderLevel,shortfall");
        assertThat(lines).contains(
                "HAN,SKU-004,Product 4,3,10,7",
                "HAN,SKU-020,Product 20,3,10,7",
                "DAD,SKU-005,Product 5,5,15,10",
                "DAD,SKU-020,Product 20,5,15,10");
        assertThat(lines.subList(1, lines.size())).noneMatch(line -> line.startsWith("SGN"));
    }
}

package com.example.stockflow.batch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Runs the low-stock report every night (cron from app.report.cron). */
@Slf4j
@Component
@RequiredArgsConstructor
public class LowStockJobScheduler {

    private final JobOperator jobOperator;
    private final Job lowStockReportJob;

    @Scheduled(cron = "${app.report.cron}")
    public void runNightly() {
        JobParameters parameters = new JobParametersBuilder()
                .addString("date", LocalDate.now().toString())
                .toJobParameters();
        try {
            JobExecution execution = jobOperator.start(lowStockReportJob, parameters);
            log.info("Nightly low-stock report finished with status {}", execution.getStatus());
        } catch (Exception e) {
            log.error("Nightly low-stock report failed", e);
        }
    }
}

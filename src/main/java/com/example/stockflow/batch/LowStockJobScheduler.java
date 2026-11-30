package com.example.stockflow.batch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;

/** Runs the low-stock report every night (cron from app.report.cron). */
@Slf4j
@Component
@RequiredArgsConstructor
public class LowStockJobScheduler {

    private final JobLauncher jobLauncher;
    private final Job lowStockReportJob;

    @Scheduled(cron = "${app.report.cron}")
    public void runNightly() {
        JobParameters parameters = new JobParametersBuilder()
                .addString("date", LocalDate.now().toString())
                .toJobParameters();
        try {
            JobExecution execution = jobLauncher.run(lowStockReportJob, parameters);
            log.info("Nightly low-stock report finished with status {}", execution.getStatus());
        } catch (Exception e) {
            log.error("Nightly low-stock report failed", e);
        }
    }
}

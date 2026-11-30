package com.example.stockflow.web;

import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.JobParametersInvalidException;
import org.springframework.batch.core.launch.JobLauncher;
import org.springframework.batch.core.repository.JobExecutionAlreadyRunningException;
import org.springframework.batch.core.repository.JobInstanceAlreadyCompleteException;
import org.springframework.batch.core.repository.JobRestartException;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/jobs")
@RequiredArgsConstructor
public class AdminJobController {

    private final JobLauncher jobLauncher;
    private final Job lowStockReportJob;

    /** Runs the low-stock report for the given date (default: today). */
    @PostMapping("/low-stock")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, Object> runLowStockReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date)
            throws JobExecutionAlreadyRunningException, JobRestartException,
            JobInstanceAlreadyCompleteException, JobParametersInvalidException {
        LocalDate reportDate = date != null ? date : LocalDate.now();
        JobParameters parameters = new JobParametersBuilder()
                .addString("date", reportDate.toString())
                .toJobParameters();
        JobExecution execution = jobLauncher.run(lowStockReportJob, parameters);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("jobExecutionId", execution.getId());
        body.put("date", reportDate.toString());
        body.put("status", execution.getStatus().toString());
        return body;
    }
}

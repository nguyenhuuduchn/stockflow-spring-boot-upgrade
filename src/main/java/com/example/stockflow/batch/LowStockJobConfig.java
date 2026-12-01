package com.example.stockflow.batch;

import com.example.stockflow.config.AppProperties;
import com.example.stockflow.domain.StockItem;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.ExecutionContextSerializer;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.database.JpaPagingItemReader;
import org.springframework.batch.infrastructure.item.database.builder.JpaPagingItemReaderBuilder;
import org.springframework.batch.infrastructure.item.file.FlatFileItemWriter;
import org.springframework.batch.infrastructure.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.transaction.PlatformTransactionManager;

import jakarta.persistence.EntityManagerFactory;
import java.nio.file.Paths;

/**
 * Spring Batch 5+ style: builders take the JobRepository / transaction manager explicitly, and there is no
 * {@code @EnableBatchProcessing}, so Spring Boot's batch auto-configuration (schema init, job runner) stays on.
 */
@Configuration
public class LowStockJobConfig {

    public static final String JOB_NAME = "lowStockReportJob";

    /**
     * Keep the JSON format of step/job ExecutionContexts written since the 2.7 version. Batch 5 defaulted to
     * Base64-encoded Java serialization ("Illegal base64 character 0x7b"); Batch 6 deprecates the Jackson 2
     * serializer, so this is the Jackson 3 one configured for the same layout (see {@link BatchContextSerializers}).
     * Spring Boot's batch auto-configuration uses this bean for the JobRepository.
     */
    @Bean
    public ExecutionContextSerializer executionContextSerializer() {
        return BatchContextSerializers.jackson2Compatible();
    }

    @Bean
    public Job lowStockReportJob(JobRepository jobRepository, Step lowStockReportStep) {
        return new JobBuilder(JOB_NAME, jobRepository)
                .start(lowStockReportStep)
                .build();
    }

    @Bean
    public Step lowStockReportStep(JobRepository jobRepository,
                                   PlatformTransactionManager transactionManager,
                                   JpaPagingItemReader<StockItem> lowStockReader,
                                   LowStockItemProcessor processor,
                                   FlatFileItemWriter<LowStockLine> lowStockWriter) {
        // Batch 6 chunk-oriented step (ChunkOrientedStep); chunk(size, transactionManager) is the legacy model,
        // deprecated in 6.0 and removed in 7.0.
        return new StepBuilder("lowStockReportStep", jobRepository)
                .<StockItem, LowStockLine>chunk(100)
                .transactionManager(transactionManager)
                .reader(lowStockReader)
                .processor(processor)
                .writer(lowStockWriter)
                .build();
    }

    @Bean
    @StepScope
    public JpaPagingItemReader<StockItem> lowStockReader(EntityManagerFactory entityManagerFactory) {
        return new JpaPagingItemReaderBuilder<StockItem>()
                .name("lowStockReader")
                .entityManagerFactory(entityManagerFactory)
                .queryString("select s from StockItem s join fetch s.product join fetch s.warehouse "
                        + "where s.quantity <= s.reorderLevel order by s.id")
                .pageSize(100)
                .build();
    }

    @Bean
    @StepScope
    public FlatFileItemWriter<LowStockLine> lowStockWriter(AppProperties properties,
                                                           @Value("#{jobParameters['date']}") String date) {
        String file = Paths.get(properties.getReport().getOutputDir(), "low-stock-" + date + ".csv").toString();
        return new FlatFileItemWriterBuilder<LowStockLine>()
                .name("lowStockWriter")
                .resource(new FileSystemResource(file))
                .headerCallback(writer -> writer.write(String.join(",", LowStockLine.FIELDS)))
                .delimited()
                .delimiter(",")
                .names(LowStockLine.FIELDS)
                .build();
    }
}

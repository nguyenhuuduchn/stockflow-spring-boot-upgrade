package com.example.stockflow.batch;

import com.example.stockflow.config.AppProperties;
import com.example.stockflow.domain.StockItem;
import lombok.RequiredArgsConstructor;
import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.configuration.annotation.EnableBatchProcessing;
import org.springframework.batch.core.configuration.annotation.JobBuilderFactory;
import org.springframework.batch.core.configuration.annotation.StepBuilderFactory;
import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.item.database.JpaPagingItemReader;
import org.springframework.batch.item.database.builder.JpaPagingItemReaderBuilder;
import org.springframework.batch.item.file.FlatFileItemWriter;
import org.springframework.batch.item.file.builder.FlatFileItemWriterBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;

import jakarta.persistence.EntityManagerFactory;
import java.nio.file.Paths;

/** Uses JobBuilderFactory / StepBuilderFactory and @EnableBatchProcessing defaults (upgrade trap #12). */
@Configuration
@EnableBatchProcessing
@RequiredArgsConstructor
public class LowStockJobConfig {

    public static final String JOB_NAME = "lowStockReportJob";

    private final JobBuilderFactory jobBuilderFactory;
    private final StepBuilderFactory stepBuilderFactory;

    @Bean
    public Job lowStockReportJob(Step lowStockReportStep) {
        return jobBuilderFactory.get(JOB_NAME)
                .start(lowStockReportStep)
                .build();
    }

    @Bean
    public Step lowStockReportStep(JpaPagingItemReader<StockItem> lowStockReader,
                                   LowStockItemProcessor processor,
                                   FlatFileItemWriter<LowStockLine> lowStockWriter) {
        return stepBuilderFactory.get("lowStockReportStep")
                .<StockItem, LowStockLine>chunk(100)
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

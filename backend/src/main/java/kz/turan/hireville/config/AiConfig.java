package kz.turan.hireville.config;

import kz.turan.hireville.ai.HttpResumeAnalysisClient;
import kz.turan.hireville.ai.ResumeAnalysisClient;
import kz.turan.hireville.ai.StubResumeAnalysisClient;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableAsync
@EnableScheduling
public class AiConfig {

    @Bean
    public ResumeAnalysisClient resumeAnalysisClient(
            @Value("${app.ai.mode:stub}") String mode,
            @Value("${app.ai.base-url:http://localhost:8000}") String baseUrl,
            @Value("${app.ai.stub-metadata-delay-ms:0}") long metadataDelayMs,
            @Value("${app.ai.stub-fail-once-marker:}") String failOnceMarker
    ) {
        return switch (mode) {
            case "stub" -> new StubResumeAnalysisClient(metadataDelayMs, failOnceMarker);
            case "http" -> new HttpResumeAnalysisClient(baseUrl);
            default -> throw new IllegalArgumentException(
                    "app.ai.mode должен быть stub или http"
            );
        };
    }

    @Bean("resumeMetadataExecutor")
    public ThreadPoolTaskExecutor resumeMetadataExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(100);
        executor.setThreadNamePrefix("resume-metadata-");
        return executor;
    }
}
package kz.turan.hireville.service;

import kz.turan.hireville.ai.AiDTO;
import kz.turan.hireville.ai.ResumeAnalysisService;
import kz.turan.hireville.repository.CheckRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import jakarta.annotation.PostConstruct;
import kz.turan.hireville.repository.NotificationRepository;

import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class CheckWorker {

    private final CheckRepository checks;
    private final ResumeAnalysisService analysis;
    private final TransactionTemplate transactions;
    private final NotificationRepository notifications;

    @PostConstruct
    public void recoverQueue() {
        Integer recovered = transactions.execute(status -> checks.recoverRunningChecks());
        if (recovered != null && recovered > 0) {
            log.info("После перезапуска возвращено в очередь резюме: {}", recovered);
        }
    }

    @Scheduled(fixedDelay = 500)
    public void runNext() {
        Optional<CheckRepository.Job> next = transactions.execute(status -> checks.claimNext());
        if (next == null || next.isEmpty()) {
            return;
        }

        CheckRepository.Job job = next.get();
        List<AiDTO.Criterion> criteria = checks.findCriteria(job.getCheckId());
        List<AiDTO.CriterionResult> results;

        try {
            results = analysis.evaluate(job.getResumeText(), criteria);
        } catch (RuntimeException exception) {
            String errorCode = errorCode(exception);

            log.warn("Оценка резюме {} в проверке {} завершилась ошибкой {}",
                    job.getResumeId(), job.getCheckId(), errorCode);

            transactions.executeWithoutResult(status -> {
                checks.fail(job, errorCode);
                finishCheck(job.getCheckId());
            });
            return;
        }

        transactions.executeWithoutResult(status -> {
            checks.complete(job, results);
            finishCheck(job.getCheckId());
        });
    }

    private void finishCheck(Long checkId) {
        if (checks.finishIfDone(checkId)) {
            notifications.enqueueCheck(checkId);
        }
    }

    private String errorCode(RuntimeException exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause instanceof HttpTimeoutException || cause instanceof SocketTimeoutException) {
                return "AI_TIMEOUT";
            }
        }

        if (exception instanceof ResourceAccessException
                || exception instanceof RestClientResponseException) {
            return "AI_UNAVAILABLE";
        }

        return "AI_INVALID_RESPONSE";
    }
}
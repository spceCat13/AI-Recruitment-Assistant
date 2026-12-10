package kz.turan.hireville.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.web.client.ResourceAccessException;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import java.util.List;

@RequiredArgsConstructor
public class StubResumeAnalysisClient implements ResumeAnalysisClient {

    private static final String NAME_PREFIX = "ФИО:";

    private final long metadataDelayMs;
    private final String failOnceMarker;
    private final Set<Long> simulatedFailures = ConcurrentHashMap.newKeySet();

    @Override
    public AiDTO.MetadataResponse extractMetadata(AiDTO.MetadataRequest request) {
        if (metadataDelayMs > 0) {
            try {
                Thread.sleep(metadataDelayMs);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Извлечение имени прервано", exception);
            }
        }

        String candidateName = request.getResumeText().lines()
                .map(String::strip)
                .filter(line -> line.startsWith(NAME_PREFIX))
                .map(line -> line.substring(NAME_PREFIX.length()).strip())
                .filter(name -> !name.isBlank())
                .findFirst()
                .orElse(null);

        return new AiDTO.MetadataResponse(candidateName);
    }

    @Override
    public AiDTO.EvaluationResponse evaluate(AiDTO.EvaluationRequest request) {
        if (!failOnceMarker.isBlank()
                && request.getResumeText().contains(failOnceMarker)
                && !request.getCriteria().isEmpty()
                && simulatedFailures.add(request.getCriteria().getFirst().getId())) {
            throw new ResourceAccessException("Тестовый сбой заглушки при оценке резюме");
        }

        List<AiDTO.CriterionResult> results = request.getCriteria().stream()
                .map(criterion -> evaluateCriterion(request.getResumeText(), criterion))
                .toList();

        return new AiDTO.EvaluationResponse(results);
    }

    private AiDTO.CriterionResult evaluateCriterion(String text, AiDTO.Criterion criterion) {
        String phrase = criterion.getText().strip();

        if (!phrase.isEmpty() && text.contains(phrase)) {
            return new AiDTO.CriterionResult(
                    criterion.getId(),
                    AiDTO.Status.MATCHED,
                    "Фраза из критерия найдена в резюме.",
                    phrase
            );
        }

        return new AiDTO.CriterionResult(
                criterion.getId(),
                AiDTO.Status.INSUFFICIENT_DATA,
                "Точная фраза из критерия не найдена.",
                null
        );
    }
}
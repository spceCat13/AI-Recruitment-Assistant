package kz.turan.hireville.ai;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ResumeAnalysisService {

    private static final int MAX_NAME_LENGTH = 150;

    private final ResumeAnalysisClient client;

    public synchronized String extractCandidateName(String resumeText) {
        AiDTO.MetadataResponse response =
                client.extractMetadata(new AiDTO.MetadataRequest(resumeText));

        if (response == null) {
            throw new IllegalStateException("ИИ вернул пустой ответ при извлечении имени");
        }
        if (response.getCandidateName() == null) {
            return null;
        }

        String name = response.getCandidateName().strip();

        if (name.isBlank() || name.length() > MAX_NAME_LENGTH || !resumeText.contains(name)) {
            return null;
        }

        return name;
    }

    public synchronized List<AiDTO.CriterionResult> evaluate(
            String resumeText,
            List<AiDTO.Criterion> criteria
    ) {
        Set<Long> remainingIds = new HashSet<>();
        for (AiDTO.Criterion criterion : criteria) {
            if (criterion.getId() == null || !remainingIds.add(criterion.getId())) {
                throw new IllegalArgumentException("У каждого критерия должен быть уникальный ID");
            }
        }

        AiDTO.EvaluationResponse response =
                client.evaluate(new AiDTO.EvaluationRequest(resumeText, criteria));

        if (response == null || response.getResults() == null) {
            throw invalidEvaluation();
        }

        List<AiDTO.CriterionResult> results = response.getResults();
        for (AiDTO.CriterionResult result : results) {
            if (result == null || !remainingIds.remove(result.getCriterionId())
                    || result.getStatus() == null
                    || result.getExplanation() == null || result.getExplanation().isBlank()) {
                throw invalidEvaluation();
            }

            String quote = result.getQuote();
            if (quote != null && (quote.isBlank() || !resumeText.contains(quote))) {
                throw invalidEvaluation();
            }
        }

        if (!remainingIds.isEmpty()) {
            throw invalidEvaluation();
        }

        return results;
    }

    private IllegalStateException invalidEvaluation() {
        return new IllegalStateException("Некорректный ответ ИИ по критериям");
    }
}
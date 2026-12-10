package kz.turan.hireville.ai;

import com.fasterxml.jackson.annotation.JsonCreator;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

public final class AiDTO {

    private AiDTO() {
    }

    @Getter
    @AllArgsConstructor
    public static class MetadataRequest {
        private final String resumeText;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class MetadataResponse {
        private String candidateName;
    }

    @Getter
    @AllArgsConstructor
    public static class EvaluationRequest {
        private final String resumeText;
        private final List<Criterion> criteria;
    }

    @Getter
    @AllArgsConstructor
    public static class Criterion {
        private final Long id;
        private final String text;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EvaluationResponse {
        private List<CriterionResult> results;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CriterionResult {
        private Long criterionId;
        private Status status;
        private String explanation;
        private String quote;
    }

    public enum Status {
        MATCHED,
        NOT_MATCHED,
        INSUFFICIENT_DATA;

        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Status fromJson(String code) {
            return Status.valueOf(code);
        }
    }
}
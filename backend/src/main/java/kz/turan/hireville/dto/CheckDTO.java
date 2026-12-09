package kz.turan.hireville.dto;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import kz.turan.hireville.ai.AiDTO;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

public final class CheckDTO {

    private CheckDTO() {
    }

    @Getter
    @Setter
    public static class StartRequest {
        @NotNull @Positive
        private Long vacancyId;

        @NotEmpty @Size(max = 20)
        private List<@NotNull @Positive Long> resumeIds;

        private boolean notifyByEmail;
    }

    @Getter
    @Setter
    public static class Query {
        private int page = 0;
        private int size = 20;
        private String q;
        private Long vacancyId;
        private String status;
        private String dateFrom;
        private String dateTo;
        private Integer minResumes;
        private Integer maxResumes;
        private Integer minCriteria;
        private Integer maxCriteria;
        private String sort = "createdAt";
        private String direction = "desc";
    }

    @Getter
    @AllArgsConstructor
    public static class Started {
        private final Long id;
        private final String status;
    }

    @Getter
    @AllArgsConstructor
    public static class Header {
        private final Long id;
        private final Long vacancyId;
        private final String vacancyName;
        private final String status;
        private final Instant createdAt;
        private final int resumeCount;
        private final int criteriaCount;
    }

    @Getter
    @AllArgsConstructor
    public static class Page {
        private final List<Header> items;
        private final int page;
        private final int size;
        private final long total;
    }

    @Getter
    @AllArgsConstructor
    public static class Progress {
        private final int total;
        private final int completed;
        private final int failed;
    }

    @Getter
    @AllArgsConstructor
    public static class Result {
        private final Long resumeId;
        private final String candidateName;
        private final String status;
        private final Integer matchedCount;
        private final int insufficientDataCount;
        private final int notMatchedCount;
        private final boolean accepted;
        private final List<AiDTO.CriterionResult> criterionResults;
        private final String errorCode;

        @Setter
        private Integer rank;
    }

    @Getter
    @AllArgsConstructor
    public static class Retried {
        private final Long id;
        private final int requeuedCount;
    }

    @Getter
    public static class Details extends Header {
        private final List<AiDTO.Criterion> criteria;
        private final Progress progress;
        private final List<Result> results;

        public Details(Header header, List<AiDTO.Criterion> criteria,
                       Progress progress, List<Result> results) {
            super(header.getId(), header.getVacancyId(), header.getVacancyName(),
                    header.getStatus(), header.getCreatedAt(),
                    header.getResumeCount(), header.getCriteriaCount());
            this.criteria = criteria;
            this.progress = progress;
            this.results = results;
        }
    }
}
package kz.turan.hireville.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

public final class AcceptedCandidateDTO {

    private AcceptedCandidateDTO() {
    }

    @Getter
    @AllArgsConstructor
    public static class Item {
        private final Long resumeId;
        private final String candidateName;
        private final Long vacancyId;
        private final String vacancyName;
        private final Instant acceptedAt;
    }

    @Getter
    @AllArgsConstructor
    public static class Page {
        private final List<Item> items;
        private final int page;
        private final int size;
        private final long total;
    }

    @Getter
    @Setter
    public static class Query {
        private int page;
        private int size = 20;
        private Long vacancyId;
        private String q;
        private String dateFrom;
        private String dateTo;
        private String sort = "acceptedAt";
        private String direction = "desc";
    }
}
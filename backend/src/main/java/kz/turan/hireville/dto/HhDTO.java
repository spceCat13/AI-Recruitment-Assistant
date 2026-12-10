package kz.turan.hireville.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

public final class HhDTO {

    private HhDTO() {
    }

    @Getter
    @Setter
    public static class CreateSource {
        @NotBlank @Size(max = 2048)
        private String vacancyUrl;
        private boolean dailyImport;
        private boolean notifyByEmail;
    }

    @Getter
    @Setter
    public static class UpdateSource {
        private Boolean dailyImport;
        private Boolean notifyByEmail;
    }

    @Getter
    @Setter
    public static class Query {
        private int page;
        private int size = 20;
        private String q;
        private String sort = "id";
        private String direction = "desc";
    }

    @Getter
    @AllArgsConstructor
    public static class Source {
        private final Long id;
        private final String vacancyUrl;
        private final String externalVacancyId;
        private final boolean dailyImport;
        private final boolean notifyByEmail;
        private final Instant lastImportAt;
        private final Integer lastImportCount;
    }

    @Getter
    @AllArgsConstructor
    public static class Page {
        private final List<Source> items;
        private final int page;
        private final int size;
        private final long total;
    }

    @Getter
    @AllArgsConstructor
    public static class ImportResult {
        private final int importedCount;
        private final List<Long> resumeIds;
        private final Instant importedAt;
    }
}
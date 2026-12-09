package kz.turan.hireville.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

public final class ResumeDTO {

    private ResumeDTO() {
    }

    @Getter
    @AllArgsConstructor
    public static class Item {

        private final Long id;
        private final String candidateName;
        private final String source;
        private final String status;
        private final Instant createdAt;
    }

    @Getter
    public static class Details extends Item {

        private final String resumeText;

        public Details(
                Long id,
                String candidateName,
                String source,
                String status,
                Instant createdAt,
                String resumeText
        ) {
            super(id, candidateName, source, status, createdAt);
            this.resumeText = resumeText;
        }
    }

    @Getter
    @Setter
    public static class UpdateName {

        @NotBlank
        @Size(max = 150)
        private String candidateName;
    }

    @Getter
    @AllArgsConstructor
    public static class ListResponse {

        private final List<Item> items;
        private final int page;
        private final int size;
        private final long total;
    }

    @Getter
    @AllArgsConstructor
    public static class UploadResponse {

        private final List<UploadItem> items;
    }

    @Getter
    @AllArgsConstructor
    public static class UploadItem {

        private final String fileName;
        private final Long resumeId;
        private final String status;
        private final String errorCode;
    }

    @Getter
    @Setter
    public static class Query {

        private int page;
        private int size = 20;
        private String q;
        private String source;
        private String status;
        private String dateFrom;
        private String dateTo;
        private String sort = "createdAt";
        private String direction = "desc";
    }
}
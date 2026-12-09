package kz.turan.hireville.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

public final class VacancyDTO {

    private VacancyDTO() {
    }

    @Getter
    @Setter
    public static class CriterionRequest {

        @NotBlank(message = "Текст критерия обязателен")
        private String text;
    }

    @Getter
    @Setter
    public static class CreateRequest {

        @NotBlank(message = "Укажи название вакансии")
        @Size(max = 150)
        private String name;

        @NotNull(message = "Передай список критериев")
        @Size(min = 1, message = "Добавь хотя бы один критерий")
        private List<@NotNull @Valid CriterionRequest> criteria;
    }

    @Getter
    @Setter
    public static class UpdateRequest {

        @Size(max = 150)
        @Pattern(regexp = "(?sU).*\\S.*", message = "Название не должно быть пустым")
        private String name;

        @Size(min = 1, message = "Добавь хотя бы один критерий")
        private List<@NotNull @Valid CriterionRequest> criteria;

        private Boolean archived;

        @AssertTrue(message = "Передай name, criteria или archived")
        public boolean isAnyFieldProvided() {
            return name != null || criteria != null || archived != null;
        }
    }

    @Getter
    @Setter
    public static class ListQuery {

        private int page;
        private int size = 20;
        private String q;
        private Boolean archived;
        private Integer minCriteria;
        private Integer maxCriteria;
        private String sort = "name";
        private String direction = "asc";
    }

    @Getter
    @AllArgsConstructor
    public static class CriterionResponse {

        private final Long id;
        private final String text;
    }

    @Getter
    @AllArgsConstructor
    public static class ItemResponse {

        private final Long id;
        private final String name;
        private final boolean archived;
        private final int criteriaCount;
    }

    @Getter
    public static class DetailsResponse extends ItemResponse {

        private final List<CriterionResponse> criteria;

        public DetailsResponse(
                Long id,
                String name,
                boolean archived,
                List<CriterionResponse> criteria
        ) {
            super(id, name, archived, criteria.size());
            this.criteria = criteria;
        }
    }

    @Getter
    @AllArgsConstructor
    public static class ListResponse {

        private final List<ItemResponse> items;
        private final int page;
        private final int size;
        private final long total;
    }
}
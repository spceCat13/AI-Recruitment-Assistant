package kz.turan.hireville.service;

import kz.turan.hireville.dto.VacancyDTO;
import kz.turan.hireville.entity.VacancyEntity;
import kz.turan.hireville.exception.VacancyApiException;
import kz.turan.hireville.repository.VacancyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class VacancyService {

    private static final Set<String> SORT_FIELDS = Set.of(
            "name", "archived", "criteriaCount"
    );

    private final VacancyRepository vacancyRepository;

    @Transactional
    public VacancyDTO.DetailsResponse create(Long ownerId, VacancyDTO.CreateRequest request) {
        VacancyEntity vacancy = new VacancyEntity(ownerId, request.getName().strip());
        addCriteria(vacancy, request.getCriteria());

        return toDetails(vacancyRepository.saveAndFlush(vacancy));
    }

    @Transactional(readOnly = true)
    public VacancyDTO.DetailsResponse get(Long ownerId, Long id) {
        VacancyEntity vacancy = vacancyRepository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(this::notFound);

        return toDetails(vacancy);
    }

    @Transactional
    public VacancyDTO.DetailsResponse update(
            Long ownerId,
            Long id,
            VacancyDTO.UpdateRequest request
    ) {
        VacancyEntity vacancy = vacancyRepository.findOwnedForUpdate(id, ownerId)
                .orElseThrow(this::notFound);

        if (request.getName() != null) {
            vacancy.changeName(request.getName().strip());
        }

        if (request.getArchived() != null) {
            vacancy.setArchived(request.getArchived());
        }

        if (request.getCriteria() != null) {
            vacancy.clearCriteria();
            vacancyRepository.flush();

            addCriteria(vacancy, request.getCriteria());
            vacancyRepository.flush();
        }

        return toDetails(vacancy);
    }

    @Transactional(readOnly = true)
    public VacancyDTO.ListResponse list(Long ownerId, VacancyDTO.ListQuery query) {
        if (query.getPage() < 0 || query.getSize() < 1 || query.getSize() > 100) {
            throw badRequest("INVALID_PAGINATION", "page должен быть от 0, size — от 1 до 100");
        }

        String sortField = query.getSort();
        if (sortField == null || !SORT_FIELDS.contains(sortField)) {
            throw badRequest("INVALID_SORT", "Допустимые поля: name, archived, criteriaCount");
        }

        Sort.Direction direction;
        if ("asc".equalsIgnoreCase(query.getDirection())) {
            direction = Sort.Direction.ASC;
        } else if ("desc".equalsIgnoreCase(query.getDirection())) {
            direction = Sort.Direction.DESC;
        } else {
            throw badRequest("INVALID_SORT", "direction должен быть asc или desc");
        }

        int min = query.getMinCriteria() == null ? 0 : query.getMinCriteria();
        int max = query.getMaxCriteria() == null ? Integer.MAX_VALUE : query.getMaxCriteria();
        if (min < 0 || max < min) {
            throw badRequest("INVALID_FILTER", "Проверь диапазон minCriteria и maxCriteria");
        }

        Boolean archived = query.getArchived();
        int archiveFilter = archived == null ? -1 : (archived ? 1 : 0);

        String text = query.getQ() == null
                ? ""
                : query.getQ().strip().toLowerCase(Locale.ROOT);

        String namePattern = "%" + text.replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_") + "%";

        Sort sort = Sort.by(direction, sortField).and(Sort.by(Sort.Direction.ASC, "id"));
        Pageable pageRequest = PageRequest.of(query.getPage(), query.getSize(), sort);

        Page<VacancyRepository.ListRow> page = vacancyRepository.findOwnedPage(
                ownerId,
                namePattern,
                archiveFilter,
                min,
                max,
                pageRequest
        );

        List<VacancyDTO.ItemResponse> items = page.getContent().stream()
                .map(row -> new VacancyDTO.ItemResponse(
                        row.getId(), row.getName(), row.getArchived(), row.getCriteriaCount()
                ))
                .toList();

        return new VacancyDTO.ListResponse(
                items, page.getNumber(), page.getSize(), page.getTotalElements()
        );
    }

    private void addCriteria(
            VacancyEntity vacancy,
            List<VacancyDTO.CriterionRequest> criteria
    ) {
        for (VacancyDTO.CriterionRequest criterion : criteria) {
            vacancy.addCriterion(criterion.getText().strip());
        }
    }

    private VacancyDTO.DetailsResponse toDetails(VacancyEntity vacancy) {
        List<VacancyDTO.CriterionResponse> criteria = vacancy.getCriteria().stream()
                .map(criterion -> new VacancyDTO.CriterionResponse(
                        criterion.getId(), criterion.getText()
                ))
                .toList();

        return new VacancyDTO.DetailsResponse(
                vacancy.getId(), vacancy.getName(), vacancy.isArchived(), criteria
        );
    }

    private VacancyApiException notFound() {
        return new VacancyApiException(
                HttpStatus.NOT_FOUND, "VACANCY_NOT_FOUND", "Вакансия не найдена"
        );
    }

    private VacancyApiException badRequest(String code, String message) {
        return new VacancyApiException(HttpStatus.BAD_REQUEST, code, message);
    }
}
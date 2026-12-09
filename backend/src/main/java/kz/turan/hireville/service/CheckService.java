package kz.turan.hireville.service;

import kz.turan.hireville.dto.CheckDTO;
import kz.turan.hireville.entity.ResumeEntity;
import kz.turan.hireville.entity.VacancyCriterionEntity;
import kz.turan.hireville.entity.VacancyEntity;
import kz.turan.hireville.exception.CheckApiException;
import kz.turan.hireville.repository.CheckRepository;
import kz.turan.hireville.repository.ResumeRepository;
import kz.turan.hireville.repository.VacancyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.dao.DuplicateKeyException;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CheckService {

    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "vacancyName", "c.vacancy_name_snapshot",
            "createdAt", "c.created_at",
            "resumeCount", "rc.resume_count",
            "criteriaCount", "cc.criteria_count",
            "status", "s.code"
    );

    private static final Set<String> STATUSES = Set.of(
            "QUEUED", "RUNNING", "COMPLETED", "COMPLETED_WITH_ERRORS", "FAILED"
    );

    private final CheckRepository checks;
    private final VacancyRepository vacancies;
    private final ResumeRepository resumes;


    @Transactional
    public CheckDTO.Started start(Long ownerId, CheckDTO.StartRequest request) {
        List<Long> resumeIds = request.getResumeIds();

        if (new HashSet<>(resumeIds).size() != resumeIds.size()) {
            throw badRequest("DUPLICATE_RESUME_IDS", "Убери повторяющиеся резюме");
        }

        VacancyEntity vacancy = vacancies.findOwnedForUpdate(request.getVacancyId(), ownerId)
                .orElseThrow(() -> notFound("VACANCY_NOT_FOUND", "Вакансия не найдена"));

        if (vacancy.isArchived()) {
            throw new CheckApiException(HttpStatus.CONFLICT, "VACANCY_ARCHIVED",
                    "Для архивной вакансии запуск недоступен");
        }

        for (Long resumeId : resumeIds.stream().sorted().toList()) {
            ResumeEntity resume = resumes.findOwnedForUpdate(resumeId, ownerId)
                    .orElseThrow(() -> notFound("RESUME_NOT_FOUND", "Резюме не найдено"));

            if (!"READY".equals(resume.getStatus().getCode())
                    || resume.getResumeText() == null || resume.getResumeText().isBlank()) {
                throw badRequest("RESUME_NOT_READY", "Выбери резюме с извлечённым текстом");
            }
        }

        Long checkId = checks.insert(ownerId, vacancy.getId(), vacancy.getName(),
                        request.isNotifyByEmail())
                .orElseThrow(() -> new CheckApiException(HttpStatus.CONFLICT,
                        "CHECK_ALREADY_RUNNING", "У тебя уже есть активная проверка"));

        for (VacancyCriterionEntity criterion : vacancy.getCriteria()) {
            checks.addCriterion(checkId, criterion.getText(), criterion.getPosition());
        }
        for (Long resumeId : resumeIds) {
            checks.addResume(checkId, resumeId);
        }

        return new CheckDTO.Started(checkId, "QUEUED");
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CheckDTO.Page list(Long ownerId, CheckDTO.Query query) {
        if (query.getPage() < 0 || query.getSize() < 1 || query.getSize() > 100) {
            throw badRequest("INVALID_PAGINATION", "page от 0, size от 1 до 100");
        }

        String sort = query.getSort() == null ? null : SORT_COLUMNS.get(query.getSort());
        String direction = query.getDirection();

        if (sort == null || (!"asc".equalsIgnoreCase(direction)
                && !"desc".equalsIgnoreCase(direction))) {
            throw badRequest("INVALID_SORT", "Проверь sort и direction");
        }
        if (query.getVacancyId() != null && query.getVacancyId() < 1) {
            throw badRequest("INVALID_FILTER", "vacancyId должен быть положительным");
        }
        if (query.getStatus() != null && !STATUSES.contains(query.getStatus())) {
            throw badRequest("INVALID_FILTER", "Неизвестный статус проверки");
        }

        Map<String, Object> params = new HashMap<>();
        params.put("ownerId", ownerId);

        StringBuilder where = new StringBuilder(" where c.owner_id = :ownerId");
        addFilter(where, params, "c.vacancy_id = :vacancyId", "vacancyId", query.getVacancyId());
        addFilter(where, params, "s.code = :status", "status", query.getStatus());

        if (query.getQ() != null && !query.getQ().isBlank()) {
            String q = query.getQ().strip().toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");

            addFilter(where, params, "lower(c.vacancy_name_snapshot) like :q escape '!'",
                    "q", "%" + q + "%");
        }

        addRange(where, params, "rc.resume_count", "Resumes",
                query.getMinResumes(), query.getMaxResumes());
        addRange(where, params, "cc.criteria_count", "Criteria",
                query.getMinCriteria(), query.getMaxCriteria());

        boolean dateOnly = query.getDateTo() != null && query.getDateTo().length() == 10;
        OffsetDateTime from = parseDate(query.getDateFrom(), false);
        OffsetDateTime to = parseDate(query.getDateTo(), dateOnly);

        if (from != null && to != null
                && (from.isAfter(to) || (dateOnly && from.isEqual(to)))) {
            throw badRequest("INVALID_DATE_RANGE", "Проверь диапазон дат");
        }

        addFilter(where, params, "c.created_at >= :dateFrom", "dateFrom", from);
        addFilter(where, params, dateOnly ? "c.created_at < :dateTo" : "c.created_at <= :dateTo",
                "dateTo", to);

        String order = sort + ("asc".equalsIgnoreCase(direction) ? " asc" : " desc") + ", c.id asc";
        long offset = (long) query.getPage() * query.getSize();

        List<CheckDTO.Header> items =
                checks.findHistory(where.toString(), params, order, query.getSize(), offset);

        return new CheckDTO.Page(items, query.getPage(), query.getSize(),
                checks.countHistory(where.toString(), params));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public CheckDTO.Details get(Long ownerId, Long checkId) {
        CheckDTO.Header header = checks.findHeader(ownerId, checkId)
                .orElseThrow(() -> notFound("CHECK_NOT_FOUND", "Проверка не найдена"));

        List<CheckDTO.Result> results = checks.findResults(checkId);
        int completed = 0;
        int failed = 0;
        int rank = 0;
        Integer previousScore = null;

        for (CheckDTO.Result result : results) {
            if ("COMPLETED".equals(result.getStatus())) {
                completed++;
                if (!Objects.equals(previousScore, result.getMatchedCount())) {
                    rank = completed;
                    previousScore = result.getMatchedCount();
                }
                result.setRank(rank);
            }
            if ("FAILED".equals(result.getStatus())) {
                failed++;
            }
        }

        return new CheckDTO.Details(header, checks.findCriteria(checkId),
                new CheckDTO.Progress(header.getResumeCount(), completed, failed), results);
    }

    @Transactional
    public CheckDTO.Retried retry(Long ownerId, Long checkId) {
        requireFinished(ownerId, checkId);
        checks.lockParticipatingResumes(checkId);

        int requeued = checks.requeueFailedResumes(checkId);
        if (requeued == 0) {
            throw new CheckApiException(HttpStatus.CONFLICT, "NO_FAILED_RESUMES",
                    "В проверке нет резюме с ошибками");
        }

        try {
            checks.requeueCheck(checkId);
        } catch (DuplicateKeyException exception) {
            throw new CheckApiException(HttpStatus.CONFLICT, "CHECK_ALREADY_RUNNING",
                    "У тебя уже есть активная проверка");
        }

        return new CheckDTO.Retried(checkId, requeued);
    }

    @Transactional
    public void delete(Long ownerId, Long checkId) {
        requireFinished(ownerId, checkId);
        checks.deleteCheck(ownerId, checkId);
    }

    private void requireFinished(Long ownerId, Long checkId) {
        long statusId = checks.lockOwnedStatusId(ownerId, checkId)
                .orElseThrow(() -> notFound("CHECK_NOT_FOUND", "Проверка не найдена"));

        if (statusId == 1 || statusId == 2) {
            throw new CheckApiException(HttpStatus.CONFLICT, "CHECK_IN_PROGRESS",
                    "Проверка ещё выполняется");
        }
    }

    private void addRange(StringBuilder where, Map<String, Object> params, String column,
                          String suffix, Integer min, Integer max) {
        if ((min != null && min < 0) || (max != null && max < 0)
                || (min != null && max != null && min > max)) {
            throw badRequest("INVALID_FILTER", "Проверь диапазон количества");
        }

        String minParam = "min" + suffix;
        String maxParam = "max" + suffix;
        addFilter(where, params, column + " >= :" + minParam, minParam, min);
        addFilter(where, params, column + " <= :" + maxParam, maxParam, max);
    }

    private void addFilter(StringBuilder where, Map<String, Object> params,
                           String expression, String name, Object value) {
        if (value != null) {
            where.append(" and ").append(expression);
            params.put(name, value);
        }
    }

    private OffsetDateTime parseDate(String value, boolean nextDay) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            if (value.length() == 10) {
                LocalDate date = LocalDate.parse(value);
                return (nextDay ? date.plusDays(1) : date).atStartOfDay().atOffset(ZoneOffset.UTC);
            }
            return OffsetDateTime.parse(value);
        } catch (DateTimeException exception) {
            throw badRequest("INVALID_DATE", "Используй YYYY-MM-DD или дату и время ISO 8601");
        }
    }

    private CheckApiException badRequest(String code, String message) {
        return new CheckApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private CheckApiException notFound(String code, String message) {
        return new CheckApiException(HttpStatus.NOT_FOUND, code, message);
    }
}
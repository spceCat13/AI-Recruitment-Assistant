package kz.turan.hireville.service;

import kz.turan.hireville.dto.AcceptedCandidateDTO;
import kz.turan.hireville.exception.AcceptedCandidateException;
import kz.turan.hireville.repository.AcceptedCandidateRepository;
import kz.turan.hireville.repository.ResumeRepository;
import kz.turan.hireville.repository.VacancyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AcceptedCandidateService {

    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "candidateName", "r.candidate_name",
            "vacancyName", "v.name",
            "acceptedAt", "a.accepted_at"
    );

    private final AcceptedCandidateRepository accepted;
    private final VacancyRepository vacancies;
    private final ResumeRepository resumes;

    @Transactional
    public AcceptedCandidateDTO.Item accept(Long ownerId, Long vacancyId, Long resumeId) {
        lockOwnedPair(ownerId, vacancyId, resumeId);
        accepted.accept(vacancyId, resumeId);
        return accepted.findOne(ownerId, vacancyId, resumeId);
    }

    @Transactional
    public void cancel(Long ownerId, Long vacancyId, Long resumeId) {
        lockOwnedPair(ownerId, vacancyId, resumeId);
        accepted.cancel(vacancyId, resumeId);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public AcceptedCandidateDTO.Page list(Long ownerId, AcceptedCandidateDTO.Query query) {
        if (query.getPage() < 0 || query.getSize() < 1 || query.getSize() > 100) {
            throw badRequest("INVALID_PAGINATION", "page от 0, size от 1 до 100");
        }

        String sort = query.getSort() == null ? null : SORT_COLUMNS.get(query.getSort());
        String direction = query.getDirection();

        if (sort == null || (!"asc".equalsIgnoreCase(direction)
                && !"desc".equalsIgnoreCase(direction))) {
            throw badRequest("INVALID_SORT", "Проверь sort и direction");
        }

        StringBuilder filters = new StringBuilder();
        Map<String, Object> params = new HashMap<>();
        params.put("ownerId", ownerId);

        if (query.getVacancyId() != null) {
            if (query.getVacancyId() < 1) {
                throw badRequest("INVALID_FILTER", "vacancyId должен быть положительным");
            }

            filters.append(" and a.vacancy_id = :vacancyId");
            params.put("vacancyId", query.getVacancyId());
        }

        if (query.getQ() != null && !query.getQ().isBlank()) {
            String search = query.getQ().strip().toLowerCase(Locale.ROOT)
                    .replace("!", "!!").replace("%", "!%").replace("_", "!_");

            filters.append("""
                     and (lower(r.candidate_name) like :q escape '!'
                          or lower(v.name) like :q escape '!')
                    """);
            params.put("q", "%" + search + "%");
        }

        boolean dateOnly = query.getDateTo() != null && query.getDateTo().length() == 10;
        OffsetDateTime from = parseDate(query.getDateFrom(), false);
        OffsetDateTime to = parseDate(query.getDateTo(), dateOnly);

        if (from != null && to != null
                && (from.isAfter(to) || (dateOnly && from.isEqual(to)))) {
            throw badRequest("INVALID_DATE_RANGE", "Проверь диапазон дат");
        }

        if (from != null) {
            filters.append(" and a.accepted_at >= :dateFrom");
            params.put("dateFrom", from);
        }
        if (to != null) {
            filters.append(dateOnly ? " and a.accepted_at < :dateTo"
                    : " and a.accepted_at <= :dateTo");
            params.put("dateTo", to);
        }

        String order = sort + ("asc".equalsIgnoreCase(direction) ? " asc" : " desc")
                + " nulls last, a.vacancy_id asc, a.resume_id asc";
        long offset = (long) query.getPage() * query.getSize();
        String where = filters.toString();

        List<AcceptedCandidateDTO.Item> items =
                accepted.findPage(where, params, order, query.getSize(), offset);

        return new AcceptedCandidateDTO.Page(
                items, query.getPage(), query.getSize(), accepted.count(where, params)
        );
    }

    private void lockOwnedPair(Long ownerId, Long vacancyId, Long resumeId) {
        vacancies.findOwnedForUpdate(vacancyId, ownerId)
                .orElseThrow(() -> new AcceptedCandidateException(
                        HttpStatus.NOT_FOUND, "VACANCY_NOT_FOUND", "Вакансия не найдена"
                ));

        resumes.findOwnedForUpdate(resumeId, ownerId)
                .orElseThrow(() -> new AcceptedCandidateException(
                        HttpStatus.NOT_FOUND, "RESUME_NOT_FOUND", "Резюме не найдено"
                ));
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

    private AcceptedCandidateException badRequest(String code, String message) {
        return new AcceptedCandidateException(HttpStatus.BAD_REQUEST, code, message);
    }
}
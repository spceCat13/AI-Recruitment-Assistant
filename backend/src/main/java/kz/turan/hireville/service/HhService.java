package kz.turan.hireville.service;

import kz.turan.hireville.dto.HhDTO;
import kz.turan.hireville.exception.HhApiException;
import kz.turan.hireville.repository.HhRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import kz.turan.hireville.repository.NotificationRepository;

import java.net.URI;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class HhService {

    private static final Set<String> HOSTS = Set.of("hh.kz", "hh.ru", "www.hh.kz", "www.hh.ru");
    private static final Pattern VACANCY_PATH = Pattern.compile("/vacancy/([0-9]{1,20})/?");

    private final NotificationRepository notifications;

    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "id", "id",
            "vacancyUrl", "vacancy_url",
            "externalVacancyId", "external_vacancy_id",
            "dailyImport", "daily_import",
            "notifyByEmail", "notify_by_email",
            "lastImportAt", "last_import_at",
            "lastImportCount", "last_import_count"
    );

    private final HhRepository hh;

    @Transactional
    public HhDTO.Source create(Long ownerId, HhDTO.CreateSource request) {
        URI url;
        try {
            url = URI.create(request.getVacancyUrl().strip());
        } catch (IllegalArgumentException exception) {
            throw invalidUrl();
        }

        String host = url.getHost();
        if (!"https".equalsIgnoreCase(url.getScheme()) || host == null
                || url.getUserInfo() != null || url.getPort() != -1) {
            throw invalidUrl();
        }

        host = host.toLowerCase(Locale.ROOT);
        if (!HOSTS.contains(host)) {
            throw invalidUrl();
        }

        Matcher matcher = VACANCY_PATH.matcher(url.getRawPath());
        if (!matcher.matches()) {
            throw invalidUrl();
        }

        String externalId = matcher.group(1);
        String canonicalUrl = "https://" + host.replaceFirst("^www\\.", "") + "/vacancy/" + externalId;

        return hh.create(ownerId, canonicalUrl, externalId,
                        request.isDailyImport(), request.isNotifyByEmail())
                .orElseThrow(() -> new HhApiException(HttpStatus.CONFLICT,
                        "HH_SOURCE_ALREADY_EXISTS", "Источник для этой вакансии уже добавлен"));
    }

    @Transactional
    public HhDTO.Source update(Long ownerId, Long id, HhDTO.UpdateSource request) {
        if (request.getDailyImport() == null && request.getNotifyByEmail() == null) {
            throw new HhApiException(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
                    "Передай dailyImport или notifyByEmail");
        }

        return hh.update(ownerId, id, request.getDailyImport(), request.getNotifyByEmail())
                .orElseThrow(this::notFound);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public HhDTO.Page list(Long ownerId, HhDTO.Query query) {
        if (query.getPage() < 0 || query.getSize() < 1 || query.getSize() > 100) {
            throw new HhApiException(HttpStatus.BAD_REQUEST, "INVALID_PAGINATION",
                    "page от 0, size от 1 до 100");
        }

        String column = query.getSort() == null ? null : SORT_COLUMNS.get(query.getSort());
        String direction = query.getDirection();
        if (column == null || (!"asc".equalsIgnoreCase(direction)
                && !"desc".equalsIgnoreCase(direction))) {
            throw new HhApiException(HttpStatus.BAD_REQUEST, "INVALID_SORT",
                    "Проверь sort и direction");
        }

        String q = query.getQ() == null ? "" : query.getQ().strip().toLowerCase(Locale.ROOT);
        String pattern = "%" + q.replace("!", "!!").replace("%", "!%").replace("_", "!_") + "%";
        String order = column + ("asc".equalsIgnoreCase(direction) ? " asc" : " desc")
                + " nulls last" + ("id".equals(column) ? "" : ", id asc");

        long offset = (long) query.getPage() * query.getSize();
        List<HhDTO.Source> items = hh.list(ownerId, pattern, order, query.getSize(), offset);

        return new HhDTO.Page(items, query.getPage(), query.getSize(), hh.count(ownerId, pattern));
    }

    @Transactional
    public HhDTO.ImportResult importNow(Long ownerId, Long id) {
        HhDTO.Source source = hh.lockSource(ownerId, id, false).orElseThrow(this::notFound);
        return importDemo(ownerId, source);
    }

    @Transactional
    public void importDue(Long ownerId, Long id) {
        hh.lockSource(ownerId, id, true).ifPresent(source -> importDemo(ownerId, source));
    }

    private HhDTO.ImportResult importDemo(Long ownerId, HhDTO.Source source) {
        List<Long> ids = new ArrayList<>();
        String prefix = source.getExternalVacancyId() + "-demo-";

        hh.insertResume(ownerId, source.getId(), prefix + "1", "Анна Орлова", """
                ФИО: Анна Орлова
                Java, Spring Boot, PostgreSQL. Разрабатывала REST API.
                """).ifPresent(ids::add);

        hh.insertResume(ownerId, source.getId(), prefix + "2", "Данияр Касымов", """
                ФИО: Данияр Касымов
                Java, SQL, JUnit. Поддерживал серверные приложения.
                """).ifPresent(ids::add);

        Instant importedAt = Instant.now();
        hh.saveImportResult(source.getId(), importedAt, ids.size());

        if (!ids.isEmpty() && source.isNotifyByEmail()) {
            notifications.enqueueHhImport(source.getId(), ids.size());
        }

        return new HhDTO.ImportResult(ids.size(), ids, importedAt);
    }

    private HhApiException invalidUrl() {
        return new HhApiException(HttpStatus.BAD_REQUEST, "INVALID_HH_VACANCY_URL",
                "Укажи HTTPS-ссылку на вакансию hh.kz/vacancy/ID или hh.ru/vacancy/ID");
    }

    private HhApiException notFound() {
        return new HhApiException(HttpStatus.NOT_FOUND, "HH_SOURCE_NOT_FOUND", "Источник HH не найден");
    }
}
package kz.turan.hireville.service;

import jakarta.persistence.criteria.Predicate;
import kz.turan.hireville.dto.ResumeDTO;
import kz.turan.hireville.entity.ResumeEntity;
import kz.turan.hireville.entity.ResumeSourceEntity;
import kz.turan.hireville.entity.ResumeStatusEntity;
import kz.turan.hireville.exception.ResumeApiException;
import kz.turan.hireville.repository.ResumeRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.core.task.TaskRejectedException;
import kz.turan.hireville.repository.CheckRepository;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeService {

    private static final int MAX_FILES = 10;
    private static final long MAX_FILE_BYTES = 5L * 1024 * 1024;

    private final ResumeMetadataService resumeMetadataService;
    private final CheckRepository checkRepository;

    private static final Map<String, String> SORT_FIELDS = Map.of(
            "candidateName", "candidateName",
            "source", "source.code",
            "status", "status.code",
            "createdAt", "createdAt"
    );

    private final ResumeRepository resumeRepository;
    private final ResumeTextExtractor textExtractor;



    public ResumeDTO.UploadResponse upload(Long ownerId, List<MultipartFile> files) {
        if (files.isEmpty() || files.size() > MAX_FILES) {
            throw badRequest("INVALID_FILE_COUNT", "Выберите от 1 до 10 файлов");
        }

        ResumeSourceEntity source = resumeRepository.findSourceByCode("MANUAL").orElseThrow();
        ResumeStatusEntity ready = resumeRepository.findStatusByCode("READY").orElseThrow();
        ResumeStatusEntity noText = resumeRepository.findStatusByCode("NO_TEXT").orElseThrow();

        List<ResumeDTO.UploadItem> items = new ArrayList<>();
        for (MultipartFile file : files) {
            items.add(uploadOne(ownerId, file, source, ready, noText));
        }

        return new ResumeDTO.UploadResponse(items);
    }

    private ResumeDTO.UploadItem uploadOne(
            Long ownerId,
            MultipartFile file,
            ResumeSourceEntity source,
            ResumeStatusEntity ready,
            ResumeStatusEntity noText
    ) {
        String fileName = fileName(file);
        int dot = fileName.lastIndexOf('.');
        String extension = dot < 0
                ? ""
                : fileName.substring(dot + 1).toLowerCase(Locale.ROOT);

        if (!extension.equals("pdf") && !extension.equals("docx")) {
            return failed(fileName, "UNSUPPORTED_FORMAT");
        }
        if (file.isEmpty()) {
            return failed(fileName, "EMPTY_FILE");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            return failed(fileName, "FILE_TOO_LARGE");
        }

        String text;
        try {
            text = textExtractor.extract(file, extension);
        } catch (IOException | RuntimeException exception) {
            return failed(fileName, "EXTRACTION_FAILED");
        }

        boolean hasText = !text.isBlank();
        ResumeStatusEntity status = hasText ? ready : noText;

        try {
            ResumeEntity saved = resumeRepository.saveAndFlush(
                    new ResumeEntity(ownerId, hasText ? text : null, source, status)
            );

            if (hasText) {
                scheduleMetadataExtraction(ownerId, saved.getId(), text);
            }

            return new ResumeDTO.UploadItem(fileName, saved.getId(), status.getCode(), null);
        } catch (DataAccessException exception) {
            log.error("Cannot store resume for user {} ({})",
                    ownerId, exception.getClass().getSimpleName());

            return failed(fileName, "STORAGE_ERROR");
        }
    }

    private void scheduleMetadataExtraction(Long ownerId, Long resumeId, String resumeText) {
        try {
            resumeMetadataService.extractInBackground(ownerId, resumeId, resumeText);
        } catch (TaskRejectedException exception) {
            log.warn("Очередь извлечения имени заполнена, резюме {}", resumeId);
        }
    }

    @Transactional(readOnly = true)
    public ResumeDTO.ListResponse list(Long ownerId, ResumeDTO.Query query) {
        if (query.getPage() < 0 || query.getSize() < 1 || query.getSize() > 100) {
            throw badRequest("INVALID_PAGINATION", "page должен быть от 0, size — от 1 до 100");
        }

        String requestedSort = query.getSort();
        String sortField = requestedSort == null ? null : SORT_FIELDS.get(requestedSort);

        if (sortField == null) {
            throw badRequest("INVALID_SORT", "Неизвестное поле сортировки");
        }

        Sort.Direction direction;
        if ("asc".equalsIgnoreCase(query.getDirection())) {
            direction = Sort.Direction.ASC;
        } else if ("desc".equalsIgnoreCase(query.getDirection())) {
            direction = Sort.Direction.DESC;
        } else {
            throw badRequest("INVALID_SORT", "direction должен быть asc или desc");
        }

        String source = filterCode(query.getSource(), List.of("MANUAL", "HH"), "source");
        String status = filterCode(query.getStatus(), List.of("READY", "NO_TEXT"), "status");

        Instant dateFrom = parseDate(query.getDateFrom(), false);
        Instant dateTo = parseDate(query.getDateTo(), true);
        boolean exclusiveDateTo = isCalendarDate(query.getDateTo());

        if (dateFrom != null && dateTo != null
                && (dateFrom.isAfter(dateTo) || (exclusiveDateTo && dateFrom.equals(dateTo)))) {
            throw badRequest("INVALID_DATE_RANGE", "Проверь диапазон дат");
        }

        Specification<ResumeEntity> specification = (root, criteriaQuery, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("ownerId"), ownerId));

            if (query.getQ() != null && !query.getQ().isBlank()) {
                String text = query.getQ().strip().toLowerCase(Locale.ROOT);
                String escaped = text.replace("\\", "\\\\")
                        .replace("%", "\\%")
                        .replace("_", "\\_");

                predicates.add(cb.like(
                        cb.lower(root.get("candidateName")),
                        "%" + escaped + "%",
                        '\\'
                ));
            }

            if (source != null) {
                predicates.add(cb.equal(root.get("source").get("code"), source));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status").get("code"), status));
            }
            if (dateFrom != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), dateFrom));
            }
            if (dateTo != null) {
                predicates.add(exclusiveDateTo
                        ? cb.lessThan(root.get("createdAt"), dateTo)
                        : cb.lessThanOrEqualTo(root.get("createdAt"), dateTo));
            }

            return cb.and(predicates.toArray(Predicate[]::new));
        };

        Sort sort = Sort.by(direction, sortField).and(Sort.by(Sort.Direction.ASC, "id"));
        Page<ResumeEntity> page = resumeRepository.findAll(
                specification,
                PageRequest.of(query.getPage(), query.getSize(), sort)
        );

        return new ResumeDTO.ListResponse(
                page.map(this::toItem).getContent(),
                page.getNumber(),
                page.getSize(),
                page.getTotalElements()
        );
    }

    @Transactional(readOnly = true)
    public ResumeDTO.Details get(Long ownerId, Long id) {
        return toDetails(findOwned(ownerId, id));
    }

    @Transactional
    public ResumeDTO.Details updateName(Long ownerId, Long id, String candidateName) {
        ResumeEntity resume = findOwned(ownerId, id);
        resume.changeCandidateName(candidateName.strip());
        return toDetails(resume);
    }

    @Transactional
    public void delete(Long ownerId, Long id) {
        resumeRepository.findOwnedForUpdate(id, ownerId).orElseThrow(this::notFound);

        if (checkRepository.isResumeInActiveCheck(id)) {
            throw new ResumeApiException(HttpStatus.CONFLICT, "RESUME_IN_ACTIVE_CHECK",
                    "Резюме участвует в активной проверке");
        }

        if (resumeRepository.deleteOwned(id, ownerId) == 0) {
            throw notFound();
        }
    }

    private ResumeEntity findOwned(Long ownerId, Long id) {
        return resumeRepository.findByIdAndOwnerId(id, ownerId)
                .orElseThrow(this::notFound);
    }

    private ResumeDTO.Item toItem(ResumeEntity resume) {
        return new ResumeDTO.Item(
                resume.getId(),
                resume.getCandidateName(),
                resume.getSource().getCode(),
                resume.getStatus().getCode(),
                resume.getCreatedAt()
        );
    }

    private ResumeDTO.Details toDetails(ResumeEntity resume) {
        return new ResumeDTO.Details(
                resume.getId(),
                resume.getCandidateName(),
                resume.getSource().getCode(),
                resume.getStatus().getCode(),
                resume.getCreatedAt(),
                resume.getResumeText()
        );
    }



    private static String fileName(MultipartFile file) {
        String original = file.getOriginalFilename();

        if (original == null || original.isBlank()) {
            return "unnamed";
        }

        String normalized = original.replace('\\', '/');
        return normalized.substring(normalized.lastIndexOf('/') + 1);
    }

    private static ResumeDTO.UploadItem failed(String fileName, String errorCode) {
        return new ResumeDTO.UploadItem(fileName, null, "FAILED", errorCode);
    }

    private static String filterCode(String value, List<String> allowed, String parameter) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (!allowed.contains(value)) {
            throw badRequest("INVALID_FILTER", "Недопустимое значение " + parameter);
        }
        return value;
    }

    private static Instant parseDate(String value, boolean endOfDay) {
        if (value == null || value.isBlank()) {
            return null;
        }

        try {
            if (isCalendarDate(value)) {
                LocalDate date = LocalDate.parse(value);
                LocalDate bound = endOfDay ? date.plusDays(1) : date;
                return bound.atStartOfDay().toInstant(ZoneOffset.UTC);
            }

            return Instant.parse(value);
        } catch (DateTimeParseException exception) {
            throw badRequest("INVALID_DATE", "Используйте YYYY-MM-DD или время в формате ISO 8601");
        }
    }

    private static boolean isCalendarDate(String value) {
        return value != null && value.length() == 10;
    }

    private static ResumeApiException badRequest(String code, String message) {
        return new ResumeApiException(HttpStatus.BAD_REQUEST, code, message);
    }

    private ResumeApiException notFound() {
        return new ResumeApiException(HttpStatus.NOT_FOUND, "RESUME_NOT_FOUND", "Резюме не найдено");
    }
}
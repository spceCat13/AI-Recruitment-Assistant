package kz.turan.hireville.repository;

import kz.turan.hireville.dto.HhDTO;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class HhRepository {

    private static final String COLUMNS = """
            id, vacancy_url, external_vacancy_id, daily_import, notify_by_email,
            last_import_at, last_import_count
            """;

    private static final String OWNER_FILTER = """
             from public.hh_sources
             where owner_id = :ownerId and lower(vacancy_url) like :q escape '!'
            """;

    private static final String DUE = """
            daily_import and coalesce(last_import_at, created_at) <= now() - interval '24 hours'
            """;

    private final JdbcClient jdbc;

    public Optional<HhDTO.Source> create(
            Long ownerId, String url, String externalId, boolean daily, boolean notify
    ) {
        return jdbc.sql("""
                insert into public.hh_sources
                    (owner_id, vacancy_url, external_vacancy_id, daily_import, notify_by_email)
                values (:ownerId, :url, :externalId, :daily, :notify)
                on conflict (owner_id, external_vacancy_id) do nothing
                returning
                """ + COLUMNS)
                .param("ownerId", ownerId).param("url", url).param("externalId", externalId)
                .param("daily", daily).param("notify", notify)
                .query(this::toSource).optional();
    }

    public Optional<HhDTO.Source> update(Long ownerId, Long id, Boolean daily, Boolean notify) {
        return jdbc.sql("""
                update public.hh_sources
                set daily_import = coalesce(:daily, daily_import),
                    notify_by_email = coalesce(:notify, notify_by_email)
                where id = :id and owner_id = :ownerId
                returning
                """ + COLUMNS)
                .param("ownerId", ownerId).param("id", id)
                .param("daily", daily, Types.BOOLEAN).param("notify", notify, Types.BOOLEAN)
                .query(this::toSource).optional();
    }

    public List<HhDTO.Source> list(Long ownerId, String q, String order, int limit, long offset) {
        return jdbc.sql("select " + COLUMNS + OWNER_FILTER + " order by " + order
                        + " limit :limit offset :offset")
                .param("ownerId", ownerId).param("q", q)
                .param("limit", limit).param("offset", offset)
                .query(this::toSource).list();
    }

    public long count(Long ownerId, String q) {
        return jdbc.sql("select count(*) " + OWNER_FILTER)
                .param("ownerId", ownerId).param("q", q).query(Long.class).single();
    }

    public Optional<HhDTO.Source> lockSource(Long ownerId, Long id, boolean dueOnly) {
        String filter = dueOnly ? " and " + DUE : "";

        return jdbc.sql("select " + COLUMNS
                        + " from public.hh_sources where id = :id and owner_id = :ownerId"
                        + filter + " for update")
                .param("id", id).param("ownerId", ownerId)
                .query(this::toSource).optional();
    }

    public List<DueSource> findDueSources() {
        return jdbc.sql("""
                select id, owner_id from public.hh_sources where
                """ + DUE + """
                order by coalesce(last_import_at, created_at), id
                limit 50
                """)
                .query((rs, row) -> new DueSource(rs.getLong("id"), rs.getLong("owner_id")))
                .list();
    }

    public Optional<Long> insertResume(Long ownerId, Long sourceId, String externalResponseId,
                                       String candidateName, String text) {
        return jdbc.sql("""
                insert into public.resumes
                    (owner_id, candidate_name, resume_text, source_id, status_id,
                     hh_source_id, external_response_id)
                values (:ownerId, :name, :text,
                        (select id from public.dict_resume_sources where code = 'HH'),
                        (select id from public.dict_resume_statuses where code = 'READY'),
                        :sourceId, :externalId)
                on conflict (hh_source_id, external_response_id) do nothing
                returning id
                """)
                .param("ownerId", ownerId).param("sourceId", sourceId)
                .param("externalId", externalResponseId)
                .param("name", candidateName).param("text", text)
                .query(Long.class).optional();
    }

    public void saveImportResult(Long sourceId, Instant importedAt, int count) {
        jdbc.sql("""
                update public.hh_sources
                set last_import_at = :at, last_import_count = :count
                where id = :sourceId
                """)
                .param("sourceId", sourceId)
                .param("at", importedAt.atOffset(ZoneOffset.UTC))
                .param("count", count)
                .update();
    }

    private HhDTO.Source toSource(ResultSet rs, int row) throws SQLException {
        OffsetDateTime lastImport = rs.getObject("last_import_at", OffsetDateTime.class);

        return new HhDTO.Source(
                rs.getLong("id"), rs.getString("vacancy_url"), rs.getString("external_vacancy_id"),
                rs.getBoolean("daily_import"), rs.getBoolean("notify_by_email"),
                lastImport == null ? null : lastImport.toInstant(),
                rs.getObject("last_import_count", Integer.class)
        );
    }

    @Getter
    @AllArgsConstructor
    public static class DueSource {
        private final Long id;
        private final Long ownerId;
    }
}
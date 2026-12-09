package kz.turan.hireville.repository;

import kz.turan.hireville.ai.AiDTO;
import kz.turan.hireville.dto.CheckDTO;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class CheckRepository {

    private static final String HEADER = """
            select c.id, c.vacancy_id, c.vacancy_name_snapshot, s.code, c.created_at,
                   rc.resume_count, cc.criteria_count
            """;

    private static final String HISTORY_FROM = """
            from public.checks c
            join public.dict_check_statuses s on s.id = c.status_id
            cross join lateral (
                select count(*)::int as resume_count from public.check_resumes r
                where r.check_id = c.id
            ) rc
            cross join lateral (
                select count(*)::int as criteria_count from public.check_criteria k
                where k.check_id = c.id
            ) cc
            """;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    public Optional<Long> insert(Long ownerId, Long vacancyId, String vacancyName, boolean notify) {
        return jdbc.sql("""
                insert into public.checks
                    (owner_id, vacancy_id, vacancy_name_snapshot, status_id, notify_by_email)
                values (:ownerId, :vacancyId, :name, 1, :notify)
                on conflict (owner_id) where status_id in (1, 2) do nothing
                returning id
                """)
                .param("ownerId", ownerId).param("vacancyId", vacancyId)
                .param("name", vacancyName).param("notify", notify)
                .query(Long.class).optional();
    }

    public void addCriterion(Long checkId, String text, int position) {
        jdbc.sql("""
                insert into public.check_criteria (check_id, text, position)
                values (:checkId, :text, :position)
                """)
                .param("checkId", checkId).param("text", text).param("position", position)
                .update();
    }

    public void addResume(Long checkId, Long resumeId) {
        jdbc.sql("""
                insert into public.check_resumes (check_id, resume_id, status_id)
                values (:checkId, :resumeId, 1)
                """)
                .param("checkId", checkId).param("resumeId", resumeId).update();
    }

    public boolean isResumeInActiveCheck(Long resumeId) {
        return jdbc.sql("""
                select exists (
                    select 1 from public.check_resumes r
                    join public.checks c on c.id = r.check_id
                    where r.resume_id = :resumeId and c.status_id in (1, 2)
                )
                """)
                .param("resumeId", resumeId).query(Boolean.class).single();
    }

    public List<CheckDTO.Header> findHistory(String where, Map<String, Object> params,
                                             String order, int size, long offset) {
        return jdbc.sql(HEADER + HISTORY_FROM + where + " order by " + order
                        + " limit :limit offset :offset")
                .params(params).param("limit", size).param("offset", offset)
                .query(this::toHeader).list();
    }

    public long countHistory(String where, Map<String, Object> params) {
        return jdbc.sql("select count(*) " + HISTORY_FROM + where).params(params)
                .query(Long.class).single();
    }

    public Optional<CheckDTO.Header> findHeader(Long ownerId, Long checkId) {
        return jdbc.sql(HEADER + HISTORY_FROM + " where c.id = :id and c.owner_id = :ownerId")
                .param("ownerId", ownerId).param("id", checkId)
                .query(this::toHeader).optional();
    }

    public List<AiDTO.Criterion> findCriteria(Long checkId) {
        return jdbc.sql("""
                select id, text from public.check_criteria
                where check_id = :id order by position
                """)
                .param("id", checkId)
                .query((rs, row) -> new AiDTO.Criterion(rs.getLong("id"), rs.getString("text")))
                .list();
    }

    public List<CheckDTO.Result> findResults(Long checkId) {
        return jdbc.sql("""
                select r.resume_id, p.candidate_name, s.code, r.matched_count,
                       r.criterion_results, r.error_code,
                       (a.resume_id is not null) as accepted
                from public.check_resumes r
                join public.checks c on c.id = r.check_id
                join public.resumes p on p.id = r.resume_id
                join public.dict_check_resume_statuses s on s.id = r.status_id
                left join public.accepted_candidates a
                    on a.vacancy_id = c.vacancy_id and a.resume_id = r.resume_id
                where r.check_id = :id
                order by r.matched_count desc nulls last, r.resume_id
                """)
                .param("id", checkId)
                .query(this::toResult)
                .list();
    }
    public Optional<Job> claimNext() {
        Optional<Long> next = jdbc.sql("""
                select c.id from public.checks c
                where c.status_id in (1, 2)
                  and exists (
                      select 1 from public.check_resumes r
                      where r.check_id = c.id and r.status_id = 1
                  )
                  and not exists (
                      select 1 from public.check_resumes r
                      where r.check_id = c.id and r.status_id = 2
                  )
                order by c.id
                limit 1 for update of c skip locked
                """).query(Long.class).optional();

        if (next.isEmpty()) {
            return Optional.empty();
        }

        Long checkId = next.get();
        Job job = jdbc.sql("""
                select r.resume_id, p.resume_text
                from public.check_resumes r
                join public.resumes p on p.id = r.resume_id
                where r.check_id = :id and r.status_id = 1
                order by r.resume_id limit 1
                """)
                .param("id", checkId)
                .query((rs, row) -> new Job(checkId, rs.getLong("resume_id"),
                        rs.getString("resume_text")))
                .single();

        jdbc.sql("""
                update public.checks
                set status_id = 2, started_at = coalesce(started_at, now())
                where id = :id
                """)
                .param("id", checkId).update();

        jdbc.sql("""
                update public.check_resumes
                set status_id = 2, started_at = now()
                where check_id = :id and resume_id = :resumeId
                """)
                .param("id", checkId).param("resumeId", job.getResumeId()).update();

        return Optional.of(job);
    }

    public void complete(Job job, List<AiDTO.CriterionResult> results) {
        int matched = (int) results.stream()
                .filter(result -> result.getStatus() == AiDTO.Status.MATCHED)
                .count();

        jdbc.sql("""
                update public.check_resumes
                set status_id = 3, matched_count = :matched,
                    criterion_results = cast(:results as jsonb),
                    error_code = null, finished_at = now()
                where check_id = :id and resume_id = :resumeId and status_id = 2
                """)
                .param("id", job.getCheckId()).param("resumeId", job.getResumeId())
                .param("matched", matched).param("results", json.writeValueAsString(results))
                .update();
    }

    public void fail(Job job, String errorCode) {
        jdbc.sql("""
                update public.check_resumes
                set status_id = 4, matched_count = null, criterion_results = null,
                    error_code = :errorCode, finished_at = now()
                where check_id = :id and resume_id = :resumeId and status_id = 2
                """)
                .param("id", job.getCheckId()).param("resumeId", job.getResumeId())
                .param("errorCode", errorCode).update();
    }

    public boolean finishIfDone(Long checkId) {
        return jdbc.sql("""
                update public.checks c
                set status_id = case
                    when not exists (
                        select 1 from public.check_resumes r
                        where r.check_id = c.id and r.status_id = 4
                    ) then 3
                    when exists (
                        select 1 from public.check_resumes r
                        where r.check_id = c.id and r.status_id = 3
                    ) then 4
                    else 5
                end,
                finished_at = now()
                where c.id = :id and c.status_id = 2 and not exists (
                    select 1 from public.check_resumes r
                    where r.check_id = c.id and r.status_id in (1, 2)
                )
                """)
                .param("id", checkId).update() == 1;
    }

    private CheckDTO.Header toHeader(ResultSet rs, int row) throws SQLException {
        return new CheckDTO.Header(rs.getLong("id"), rs.getLong("vacancy_id"),
                rs.getString("vacancy_name_snapshot"), rs.getString("code"),
                rs.getObject("created_at", OffsetDateTime.class).toInstant(),
                rs.getInt("resume_count"), rs.getInt("criteria_count"));
    }

    private CheckDTO.Result toResult(ResultSet rs, int row) throws SQLException {
        String stored = rs.getString("criterion_results");
        List<AiDTO.CriterionResult> results = stored == null
                ? List.of()
                : json.readValue(stored, new TypeReference<List<AiDTO.CriterionResult>>() {});

        int insufficient = 0;
        int notMatched = 0;

        for (AiDTO.CriterionResult result : results) {
            if (result.getStatus() == AiDTO.Status.INSUFFICIENT_DATA) {
                insufficient++;
            }
            if (result.getStatus() == AiDTO.Status.NOT_MATCHED) {
                notMatched++;
            }
        }

        return new CheckDTO.Result(
                rs.getLong("resume_id"), rs.getString("candidate_name"),
                rs.getString("code"), rs.getObject("matched_count", Integer.class),
                insufficient, notMatched, rs.getBoolean("accepted"),
                results, rs.getString("error_code"), null
        );
    }

    public Optional<Long> lockOwnedStatusId(Long ownerId, Long checkId) {
        return jdbc.sql("""
                select c.status_id from public.checks c
                where c.id = :id and c.owner_id = :ownerId
                for update of c
                """)
                .param("id", checkId).param("ownerId", ownerId)
                .query(Long.class).optional();
    }

    public void lockParticipatingResumes(Long checkId) {
        jdbc.sql("""
                select p.id from public.check_resumes r
                join public.resumes p on p.id = r.resume_id
                where r.check_id = :id
                order by p.id
                for update of p
                """)
                .param("id", checkId).query(Long.class).list();
    }

    public int requeueFailedResumes(Long checkId) {
        return jdbc.sql("""
                update public.check_resumes
                set status_id = 1, matched_count = null, criterion_results = null,
                    error_code = null, started_at = null, finished_at = null
                where check_id = :id and status_id = 4
                """)
                .param("id", checkId).update();
    }

    public void requeueCheck(Long checkId) {
        jdbc.sql("""
                update public.checks
                set status_id = 1, finished_at = null
                where id = :id
                """)
                .param("id", checkId).update();
    }

    public void deleteCheck(Long ownerId, Long checkId) {
        jdbc.sql("""
                delete from public.checks
                where id = :id and owner_id = :ownerId
                """)
                .param("id", checkId).param("ownerId", ownerId).update();
    }

    public int recoverRunningChecks() {
        jdbc.sql("""
                update public.checks
                set status_id = 1, finished_at = null
                where status_id = 2
                """).update();

        return jdbc.sql("""
                update public.check_resumes r
                set status_id = 1, started_at = null
                from public.checks c
                where c.id = r.check_id and c.status_id = 1 and r.status_id = 2
                """).update();
    }

    @Getter
    @AllArgsConstructor
    public static class Job {
        private final Long checkId;
        private final Long resumeId;
        private final String resumeText;
    }
}
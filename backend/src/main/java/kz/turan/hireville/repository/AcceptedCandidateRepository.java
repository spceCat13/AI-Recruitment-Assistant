package kz.turan.hireville.repository;

import kz.turan.hireville.dto.AcceptedCandidateDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;

@Repository
@RequiredArgsConstructor
public class AcceptedCandidateRepository {

    private static final String SELECT = """
            select a.resume_id, r.candidate_name, a.vacancy_id, v.name as vacancy_name,
                   a.accepted_at
            """;

    private static final String FROM = """
            from public.accepted_candidates a
            join public.vacancies v on v.id = a.vacancy_id
            join public.resumes r on r.id = a.resume_id
            where v.owner_id = :ownerId and r.owner_id = :ownerId
            """;

    private final JdbcClient jdbc;

    public void accept(Long vacancyId, Long resumeId) {
        jdbc.sql("""
                insert into public.accepted_candidates (vacancy_id, resume_id)
                values (:vacancyId, :resumeId)
                on conflict (vacancy_id, resume_id) do nothing
                """)
                .param("vacancyId", vacancyId)
                .param("resumeId", resumeId)
                .update();
    }

    public void cancel(Long vacancyId, Long resumeId) {
        jdbc.sql("""
                delete from public.accepted_candidates
                where vacancy_id = :vacancyId and resume_id = :resumeId
                """)
                .param("vacancyId", vacancyId)
                .param("resumeId", resumeId)
                .update();
    }

    public AcceptedCandidateDTO.Item findOne(Long ownerId, Long vacancyId, Long resumeId) {
        return jdbc.sql(SELECT + FROM + """
                 and a.vacancy_id = :vacancyId and a.resume_id = :resumeId
                """)
                .param("ownerId", ownerId)
                .param("vacancyId", vacancyId)
                .param("resumeId", resumeId)
                .query(this::toItem)
                .single();
    }

    public List<AcceptedCandidateDTO.Item> findPage(
            String filters, Map<String, Object> params, String order, int size, long offset
    ) {
        return jdbc.sql(SELECT + FROM + filters + " order by " + order
                        + " limit :limit offset :offset")
                .params(params)
                .param("limit", size)
                .param("offset", offset)
                .query(this::toItem)
                .list();
    }

    public long count(String filters, Map<String, Object> params) {
        return jdbc.sql("select count(*) " + FROM + filters)
                .params(params)
                .query(Long.class)
                .single();
    }

    private AcceptedCandidateDTO.Item toItem(ResultSet rs, int row) throws SQLException {
        return new AcceptedCandidateDTO.Item(
                rs.getLong("resume_id"),
                rs.getString("candidate_name"),
                rs.getLong("vacancy_id"),
                rs.getString("vacancy_name"),
                rs.getObject("accepted_at", OffsetDateTime.class).toInstant()
        );
    }
}
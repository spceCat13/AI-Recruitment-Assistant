package kz.turan.hireville.repository;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
@RequiredArgsConstructor
public class NotificationRepository {

    private final JdbcClient jdbc;

    public void enqueueCheck(Long checkId) {
        jdbc.sql("""
                insert into public.notifications
                    (recipient_user_id, event, check_id, status_id, subject, body)
                select c.owner_id, 'CHECK_FINISHED', c.id, 1, 'Hireville — проверка завершена',
                       concat('Вакансия: ', c.vacancy_name_snapshot, chr(10),
                              'Результат: ', s.name)
                from public.checks c
                join public.dict_check_statuses s on s.id = c.status_id
                where c.id = :id and c.notify_by_email and c.status_id in (3, 4, 5)
                """)
                .param("id", checkId).update();
    }

    public void enqueueHhImport(Long sourceId, int importedCount) {
        jdbc.sql("""
                insert into public.notifications
                    (recipient_user_id, event, hh_source_id, status_id, subject, body)
                select h.owner_id, 'HH_IMPORTED', h.id, 1, 'Hireville — новые отклики HH',
                       concat('Добавлено резюме: ', :count, chr(10),
                              'Источник: ', h.vacancy_url)
                from public.hh_sources h
                where h.id = :id and h.notify_by_email and :count > 0
                """)
                .param("id", sourceId).param("count", importedCount).update();
    }

    public Optional<PendingMail> lockNext() {
        return jdbc.sql("""
                select n.id, u.email, n.check_id, n.subject, n.body
                from public.notifications n
                join public.users u on u.id = n.recipient_user_id
                where n.status_id = 1
                order by n.id
                limit 1 for update of n skip locked
                """)
                .query((rs, row) -> new PendingMail(
                        rs.getLong("id"), rs.getString("email"),
                        rs.getObject("check_id", Long.class),
                        rs.getString("subject"), rs.getString("body")
                ))
                .optional();
    }

    public void markSent(Long id) {
        jdbc.sql("""
                update public.notifications
                set status_id = 2, sent_at = now()
                where id = :id
                """)
                .param("id", id).update();
    }

    public void markFailed(Long id) {
        jdbc.sql("""
                update public.notifications
                set status_id = 3
                where id = :id
                """)
                .param("id", id).update();
    }

    @Getter
    @AllArgsConstructor
    public static class PendingMail {
        private final Long id;
        private final String email;
        private final Long checkId;
        private final String subject;
        private final String body;
    }
}
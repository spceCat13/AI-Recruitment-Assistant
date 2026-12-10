package kz.turan.hireville.repository;

import jakarta.persistence.LockModeType;
import kz.turan.hireville.entity.VacancyEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface VacancyRepository extends JpaRepository<VacancyEntity, Long> {

    String LIST_FILTERS = """
            from VacancyEntity v
            where v.ownerId = :ownerId
              and lower(v.name) like :namePattern escape '!'
              and (
                  :archiveFilter = -1
                  or (:archiveFilter = 0 and v.archivedAt is null)
                  or (:archiveFilter = 1 and v.archivedAt is not null)
              )
              and size(v.criteria) between :minCriteria and :maxCriteria
            """;

    Optional<VacancyEntity> findByIdAndOwnerId(Long id, Long ownerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select v from VacancyEntity v
            where v.id = :id and v.ownerId = :ownerId
            """)
    Optional<VacancyEntity> findOwnedForUpdate(
            @Param("id") Long id,
            @Param("ownerId") Long ownerId
    );

    @Query(
            value = """
                    select v.id as id,
                           v.name as name,
                           case when v.archivedAt is null then false else true end as archived,
                           size(v.criteria) as criteriaCount
                    """ + LIST_FILTERS,
            countQuery = "select count(v) " + LIST_FILTERS
    )
    Page<ListRow> findOwnedPage(
            @Param("ownerId") Long ownerId,
            @Param("namePattern") String namePattern,
            @Param("archiveFilter") int archiveFilter,
            @Param("minCriteria") int minCriteria,
            @Param("maxCriteria") int maxCriteria,
            Pageable pageable
    );

    interface ListRow {

        Long getId();

        String getName();

        boolean getArchived();

        int getCriteriaCount();
    }
}
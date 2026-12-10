package kz.turan.hireville.repository;

import kz.turan.hireville.entity.ResumeEntity;
import kz.turan.hireville.entity.ResumeSourceEntity;
import kz.turan.hireville.entity.ResumeStatusEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;

import java.util.Optional;

public interface ResumeRepository
        extends JpaRepository<ResumeEntity, Long>, JpaSpecificationExecutor<ResumeEntity> {

    @Override
    @EntityGraph(attributePaths = {"source", "status"})
    Page<ResumeEntity> findAll(Specification<ResumeEntity> specification, Pageable pageable);

    @EntityGraph(attributePaths = {"source", "status"})
    Optional<ResumeEntity> findByIdAndOwnerId(Long id, Long ownerId);

    @Query("select s from ResumeSourceEntity s where s.code = :code")
    Optional<ResumeSourceEntity> findSourceByCode(@Param("code") String code);

    @Query("select s from ResumeStatusEntity s where s.code = :code")
    Optional<ResumeStatusEntity> findStatusByCode(@Param("code") String code);

    @Modifying
    @Query("delete from ResumeEntity r where r.id = :id and r.ownerId = :ownerId")
    int deleteOwned(@Param("id") Long id, @Param("ownerId") Long ownerId);

    @Transactional
    @Modifying
    @Query("""
            update ResumeEntity r
            set r.candidateName = :candidateName
            where r.id = :id and r.ownerId = :ownerId and r.candidateName is null
            """)
    int fillCandidateNameIfAbsent(
            @Param("id") Long id,
            @Param("ownerId") Long ownerId,
            @Param("candidateName") String candidateName
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ResumeEntity r where r.id = :id and r.ownerId = :ownerId")
    Optional<ResumeEntity> findOwnedForUpdate(
            @Param("id") Long id,
            @Param("ownerId") Long ownerId
    );
}
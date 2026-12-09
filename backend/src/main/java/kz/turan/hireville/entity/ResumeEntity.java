package kz.turan.hireville.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Getter
@Entity
@Table(name = "resumes")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ResumeEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(name = "candidate_name", length = 150)
    private String candidateName;

    @Column(name = "resume_text", columnDefinition = "text", updatable = false)
    private String resumeText;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "source_id", nullable = false, updatable = false)
    private ResumeSourceEntity source;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "status_id", nullable = false, updatable = false)
    private ResumeStatusEntity status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    public ResumeEntity(
            Long ownerId,
            String resumeText,
            ResumeSourceEntity source,
            ResumeStatusEntity status
    ) {
        this.ownerId = ownerId;
        this.resumeText = resumeText;
        this.source = source;
        this.status = status;
    }

    public void changeCandidateName(String candidateName) {
        this.candidateName = candidateName;
    }
}
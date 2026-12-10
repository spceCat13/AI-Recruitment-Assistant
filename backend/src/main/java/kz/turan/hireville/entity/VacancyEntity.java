package kz.turan.hireville.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Getter
@Entity
@Table(name = "vacancies")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class VacancyEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(nullable = false, length = 150)
    private String name;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "archived_at")
    private Instant archivedAt;

    @OneToMany(mappedBy = "vacancy", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<VacancyCriterionEntity> criteria = new ArrayList<>();

    public VacancyEntity(Long ownerId, String name) {
        this.ownerId = ownerId;
        this.name = name;
    }

    public void changeName(String name) {
        this.name = name;
    }

    public boolean isArchived() {
        return archivedAt != null;
    }

    public void setArchived(boolean archived) {
        if (archived && archivedAt == null) {
            archivedAt = Instant.now();
        } else if (!archived) {
            archivedAt = null;
        }
    }

    public void addCriterion(String text) {
        criteria.add(new VacancyCriterionEntity(this, text, criteria.size()));
    }

    public void clearCriteria() {
        criteria.clear();
    }
}
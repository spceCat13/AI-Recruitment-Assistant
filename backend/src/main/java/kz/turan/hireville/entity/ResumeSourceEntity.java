package kz.turan.hireville.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "dict_resume_sources")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ResumeSourceEntity {

    @Id
    private Long id;

    private String code;
}
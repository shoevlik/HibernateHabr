package ru.habr.hibernate.example.entity;

import jakarta.persistence.*;
import lombok.*;

import java.util.Objects;

@Entity
@Table(name = "infos")
@Getter
@Setter
@NoArgsConstructor
public class Info {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "image_url", length = 512)
    private String imageUrl;
    @Column(name = "full_text_url", length = 512)
    private String fullTextUrl;
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "publication_id", nullable = false, unique = true)
    private Publication publication;
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Info that)) return false;
        return id != null && Objects.equals(id, that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }
}


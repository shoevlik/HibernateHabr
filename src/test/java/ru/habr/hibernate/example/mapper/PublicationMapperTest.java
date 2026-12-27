package ru.habr.hibernate.example.mapper;

import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PublicationMapperTest {

    private final PublicationMapper mapper = new PublicationMapper();

    private ParsedPublicationDto sampleDto() {
        return new ParsedPublicationDto(
                "Java ORM",
                LocalDateTime.of(2026, 12, 25, 10, 0),
                5,
                1200,
                "Превью",
                "https://example.com/img.png",
                "https://habr.com/ru/articles/100001/",
                new ParsedPublicationDto.ParsedAuthorDto("author1", "Иван", new BigDecimal("4.50"), 100),
                java.util.List.of(new ParsedPublicationDto.ParsedCategoryDto("java", "Java"))
        );
    }

    @Test
    void toPublicationEntity_shouldSetBidirectionalLinks() {
        ParsedPublicationDto dto = sampleDto();

        Author author = mapper.toAuthorEntity(dto.author());
        Category category = mapper.toCategoryEntity(dto.categories().get(0));
        Set<Category> categories = Set.of(category);
        Publication publication = mapper.toPublicationEntity(dto, author, categories);

        assertEquals(dto.title(), publication.getTitle());
        assertEquals(dto.fullTextUrl(), publication.getInfo().getFullTextUrl());

        assertSame(publication, publication.getInfo().getPublication());
        assertSame(author, publication.getAuthor());
        assertTrue(publication.getCategories().contains(category));
        assertTrue(category.getPublications().contains(publication));
    }

    @Test
    void updatePublicationEntity_shouldKeepIdAndUpdateFields() {
        Publication existing = new Publication();
        existing.setId(42L);
        existing.setTitle("Старый заголовок");

        ParsedPublicationDto dto = sampleDto();
        Author author = mapper.toAuthorEntity(dto.author());
        Category category = mapper.toCategoryEntity(dto.categories().get(0));

        mapper.updatePublicationEntity(existing, dto, author, Set.of(category));

        assertEquals(42L, existing.getId());
        assertEquals("Java ORM", existing.getTitle());
        assertEquals(dto.viewsCount(), existing.getViewsCount());
        assertEquals(dto.fullTextUrl(), existing.getInfo().getFullTextUrl());
    }
}
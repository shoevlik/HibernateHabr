package ru.habr.hibernate.example.service;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ArticleUpsertServiceTest {

    @Mock private SessionFactory sessionFactory;
    @Mock private Session session;
    @Mock private Transaction transaction;

    @Mock private AuthorRepository authorRepository;
    @Mock private CategoryRepository categoryRepository;
    @Mock private PublicationRepository publicationRepository;

    @Spy
    private PublicationMapper publicationMapper = new PublicationMapper();

    private ArticleUpsertService service;

    @BeforeEach
    void setUp() {
        lenient().when(sessionFactory.getCurrentSession()).thenReturn(session);
        lenient().when(session.beginTransaction()).thenReturn(transaction);
        lenient().when(transaction.isActive()).thenReturn(true);

        service = new ArticleUpsertService(
                sessionFactory,
                authorRepository,
                categoryRepository,
                publicationRepository,
                publicationMapper
        );
    }

    private ParsedPublicationDto dto(String url, String title) {
        return new ParsedPublicationDto(
                title,
                LocalDateTime.now(),
                5,
                100,
                "Превью",
                "https://example.com/img.png",
                url,
                new ParsedPublicationDto.ParsedAuthorDto(
                        "nick", "Name", new BigDecimal("4.20"), 10
                ),
                List.of(new ParsedPublicationDto.ParsedCategoryDto("java", "Java"))
        );
    }

    @Test
    void upsert_newArticle_shouldSaveAndCommit() {
        ParsedPublicationDto dto = dto("https://habr.com/ru/articles/1/", "Новая");

        when(authorRepository.findByNickname("nick")).thenReturn(Optional.empty());
        when(authorRepository.save(any(Author.class))).thenAnswer(inv -> inv.getArgument(0));

        when(categoryRepository.findBySlug("java")).thenReturn(Optional.empty());
        when(categoryRepository.save(any(Category.class))).thenAnswer(inv -> inv.getArgument(0));

        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl())).thenReturn(Optional.empty());

        service.upsert(dto);

        verify(authorRepository).save(any(Author.class));
        verify(categoryRepository).save(any(Category.class));
        verify(publicationRepository).save(any(Publication.class));
        verify(transaction).commit();
        verify(transaction, never()).rollback();
    }

    @Test
    void upsert_existingArticle_shouldUpdateWithoutNewSaveAndCommit() {
        ParsedPublicationDto dto = dto("https://habr.com/ru/articles/1/", "Обновлённая");
        Publication existing = new Publication();
        existing.setId(10L);

        when(authorRepository.findByNickname("nick")).thenReturn(Optional.of(new Author()));
        when(categoryRepository.findBySlug("java")).thenReturn(Optional.of(new Category()));
        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl())).thenReturn(Optional.of(existing));

        service.upsert(dto);

        verify(publicationMapper).updatePublicationEntity(eq(existing), eq(dto), any(), any());
        verify(publicationRepository, never()).save(any());
        verify(transaction).commit();
    }

    @Test
    void upsert_whenError_shouldRollback() {
        ParsedPublicationDto dto = dto("https://habr.com/ru/articles/1/", "Ошибка");

        when(authorRepository.findByNickname("nick")).thenReturn(Optional.empty());
        when(authorRepository.save(any(Author.class))).thenAnswer(inv -> inv.getArgument(0));
        when(categoryRepository.findBySlug("java")).thenReturn(Optional.of(new Category()));
        when(publicationRepository.findByFullTextUrl(dto.fullTextUrl())).thenReturn(Optional.empty());
        when(publicationRepository.save(any(Publication.class))).thenThrow(new RuntimeException("DB error"));

        assertDoesNotThrow(() -> service.upsert(dto));

        verify(transaction).rollback();
        verify(transaction, never()).commit();
    }
}

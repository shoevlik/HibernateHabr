package ru.habr.hibernate.example.integration;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.junit.jupiter.api.*;

import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;
import ru.habr.hibernate.example.service.ArticleUpsertService;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class HabrSyncIntegrationTest {

    private SessionFactory sessionFactory;
    private ArticleUpsertService service;
    private PublicationRepository publicationRepository;
    private AuthorRepository authorRepository;
    private CategoryRepository categoryRepository;

    @BeforeAll
    static void beforeAll() {
        System.setProperty("hibernate.config", "hibernate.cfg.xml");
    }

    @BeforeEach
    void setUp() {
        sessionFactory = new Configuration()
                .configure("hibernate.cfg.xml")
                .buildSessionFactory();

        authorRepository = new AuthorRepository(sessionFactory);
        categoryRepository = new CategoryRepository(sessionFactory);
        publicationRepository = new PublicationRepository(sessionFactory);

        service = new ArticleUpsertService(
                sessionFactory,
                authorRepository,
                categoryRepository,
                publicationRepository,
                new PublicationMapper()
        );
    }

    @AfterEach
    void tearDown() {
        if (sessionFactory != null && sessionFactory.isOpen()) {
            sessionFactory.close();
        }
    }

    private ParsedPublicationDto dto(String url, String title, int views, String rating) {
        return new ParsedPublicationDto(
                title,
                LocalDateTime.now(),
                5,
                views,
                "Превью",
                "https://example.com/i.png",
                url,
                new ParsedPublicationDto.ParsedAuthorDto(
                        "shared_author", "Общий автор", new BigDecimal(rating), 100
                ),
                List.of(new ParsedPublicationDto.ParsedCategoryDto("java", "Java"))
        );
    }

    @Test
    void insert_shouldNotDuplicateSharedAuthorAndCategory() {
        service.upsert(dto("https://habr.com/ru/articles/1/", "Статья 1", 10, "4.1"));
        service.upsert(dto("https://habr.com/ru/articles/2/", "Статья 2", 20, "4.2"));

        Session session = sessionFactory.getCurrentSession();
        var tx = session.beginTransaction();

        Long authors = session.createQuery("select count(a) from Author a", Long.class).getSingleResult();
        Long categories = session.createQuery("select count(c) from Category c", Long.class).getSingleResult();
        Long publications = session.createQuery("select count(p) from Publication p", Long.class).getSingleResult();

        tx.commit();

        assertEquals(1L, authors);
        assertEquals(1L, categories);
        assertEquals(2L, publications);
    }

    @Test
    void secondSync_shouldUpdateViewsAndRatingWithoutDuplicates() {
        String url = "https://habr.com/ru/articles/1/";
        service.upsert(dto(url, "Статья 1", 10, "4.1"));
        service.upsert(dto(url, "Статья 1 (обновлена)", 999, "4.9"));

        Session session = sessionFactory.getCurrentSession();
        var tx = session.beginTransaction();

        Publication p = session.createQuery("select p from Publication p join fetch p.info where p.info.fullTextUrl = :u", Publication.class)
                .setParameter("u", url)
                .getSingleResult();
        Author a = session.createQuery("select a from Author a where a.nickname = :n", Author.class)
                .setParameter("n", "shared_author")
                .getSingleResult();

        tx.commit();

        assertEquals("Статья 1 (обновлена)", p.getTitle());
        assertEquals(999, p.getViewsCount());
        assertEquals(0, new BigDecimal("4.9").compareTo(a.getRating()));
    }

    @Test
    void invalidData_shouldRollbackAndNotLeaveOrphans() {
        ParsedPublicationDto invalid = new ParsedPublicationDto(
                null,
                LocalDateTime.now(),
                5,
                10,
                "Превью",
                null,
                "https://habr.com/ru/articles/bad/",
                new ParsedPublicationDto.ParsedAuthorDto(
                        "orphan_author", "Осиротевший", BigDecimal.ONE, 1
                ),
                List.of(new ParsedPublicationDto.ParsedCategoryDto("orphan_cat", "Осиротевшая"))
        );

        assertDoesNotThrow(() -> service.upsert(invalid));

        Session session = sessionFactory.getCurrentSession();
        var tx = session.beginTransaction();

        Long pubs = session.createQuery("select count(p) from Publication p", Long.class).getSingleResult();
        Long authors = session.createQuery("select count(a) from Author a", Long.class).getSingleResult();
        Long cats = session.createQuery("select count(c) from Category c", Long.class).getSingleResult();

        tx.commit();

        assertEquals(0L, pubs);
        assertEquals(0L, authors);
        assertEquals(0L, cats);
    }
}
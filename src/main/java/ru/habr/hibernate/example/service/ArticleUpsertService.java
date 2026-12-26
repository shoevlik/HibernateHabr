package ru.habr.hibernate.example.service;

import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;

import java.util.HashSet;
import java.util.Set;

public class ArticleUpsertService {

    private static final Logger log = LoggerFactory.getLogger(ArticleUpsertService.class);

    private final SessionFactory sessionFactory;
    private final AuthorRepository authorRepository;
    private final CategoryRepository categoryRepository;
    private final PublicationRepository publicationRepository;
    private final PublicationMapper publicationMapper;

    public ArticleUpsertService(SessionFactory sessionFactory,
                                AuthorRepository authorRepository,
                                CategoryRepository categoryRepository,
                                PublicationRepository publicationRepository,
                                PublicationMapper publicationMapper) {
        this.sessionFactory = sessionFactory;
        this.authorRepository = authorRepository;
        this.categoryRepository = categoryRepository;
        this.publicationRepository = publicationRepository;
        this.publicationMapper = publicationMapper;
    }

    public void upsert(ParsedPublicationDto dto) {
        Session session = sessionFactory.getCurrentSession();
        Transaction transaction = session.beginTransaction();

        try {
            Author author = resolveAuthor(dto);
            Set<Category> categories = resolveCategories(dto);

            publicationRepository.findByFullTextUrl(dto.fullTextUrl())
                    .ifPresentOrElse(
                            existingPub -> {
                                publicationMapper.updatePublicationEntity(existingPub, dto, author, categories);
                                log.info("Обновлена публикация: {}", dto.title());
                            },
                            () -> {
                                Publication newPub = publicationMapper.toPublicationEntity(dto, author, categories);
                                publicationRepository.save(newPub);
                                log.info("Сохранена новая публикация: {}", dto.title());
                            }
                    );

            transaction.commit();
        } catch (Exception e) {
            if (transaction != null && transaction.isActive()) {
                transaction.rollback();
            }
            log.error("Ошибка синхронизации статьи [{}]: {}",
                    dto.fullTextUrl(), e.getMessage(), e);
        }
    }

    private Author resolveAuthor(ParsedPublicationDto dto) {
        if (dto.author() == null) {
            return null;
        }
        return authorRepository.findByNickname(dto.author().nickname())
                .map(existing -> {
                    publicationMapper.updateAuthorEntity(existing, dto.author());
                    return existing;
                })
                .orElseGet(() -> {
                    Author newAuthor = publicationMapper.toAuthorEntity(dto.author());
                    return authorRepository.save(newAuthor);
                });
    }

    private Set<Category> resolveCategories(ParsedPublicationDto dto) {
        Set<Category> categories = new HashSet<>();
        if (dto.categories() == null) {
            return categories;
        }
        for (ParsedPublicationDto.ParsedCategoryDto catDto : dto.categories()) {
            Category category = categoryRepository.findBySlug(catDto.slug())
                    .map(existing -> {
                        publicationMapper.updateCategoryEntity(existing, catDto);
                        return existing;
                    })
                    .orElseGet(() -> {
                        Category newCategory = publicationMapper.toCategoryEntity(catDto);
                        return categoryRepository.save(newCategory);
                    });
            categories.add(category);
        }
        return categories;
    }
}

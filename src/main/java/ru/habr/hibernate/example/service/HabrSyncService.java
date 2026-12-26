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
import java.util.List;
import java.util.Set;

public class HabrSyncService {

    private static final Logger log = LoggerFactory.getLogger(HabrSyncService.class);

    private final SessionFactory sessionFactory;
    private final AuthorRepository authorRepository;
    private final CategoryRepository categoryRepository;
    private final PublicationRepository publicationRepository;
    private final PublicationMapper publicationMapper;

    public HabrSyncService(SessionFactory sessionFactory,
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

    public void saveOrUpdateArticles(List<ParsedPublicationDto> articles) {
        if (articles == null || articles.isEmpty()) {
            log.info("Список статей пуст, синхронизация не требуется.");
            return;
        }

        for (ParsedPublicationDto dto : articles) {
            saveOrUpdateSingleArticle(dto);
        }
    }

    private void saveOrUpdateSingleArticle(ParsedPublicationDto dto) {
        Session session = sessionFactory.getCurrentSession();
        Transaction transaction = session.beginTransaction();

        try {
            Author author;
            if (dto.author() != null) {
                author = authorRepository.findByNickname(dto.author().nickname())
                        .map(existingAuthor -> {
                            publicationMapper.updateAuthorEntity(existingAuthor, dto.author());
                            return existingAuthor;
                        })
                        .orElseGet(() -> {
                            Author newAuthor = publicationMapper.toAuthorEntity(dto.author());
                            return authorRepository.save(newAuthor);
                        });
            } else {
                author = null;
            }

            Set<Category> categories = new HashSet<>();
            if (dto.categories() != null) {
                for (ParsedPublicationDto.ParsedCategoryDto catDto : dto.categories()) {
                    Category category = categoryRepository.findBySlug(catDto.slug())
                            .map(existingCategory -> {
                                publicationMapper.updateCategoryEntity(existingCategory, catDto);
                                return existingCategory;
                            })
                            .orElseGet(() -> {
                                Category newCategory = publicationMapper.toCategoryEntity(catDto);
                                return categoryRepository.save(newCategory);
                            });
                    categories.add(category);
                }
            }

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
            log.error("Ошибка при синхронизации статьи [{}]: {}", dto.fullTextUrl(), e.getMessage(), e);
        }
    }
}

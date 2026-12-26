package ru.habr.hibernate.example.repository;

import org.hibernate.SessionFactory;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Category;
import ru.habr.hibernate.example.entity.Publication;

import java.util.List;
import java.util.Optional;

public class CategoryRepository extends BaseRepository<Category, Long>{
    public CategoryRepository(SessionFactory sessionFactory) {
        super(sessionFactory, Category.class);
    }
    public Optional<Category> findBySlug(String slug) {
        return getSession()
                .createQuery("FROM Category a WHERE a.slug = :slug", Category.class)
                .setParameter("slug", slug)
                .uniqueResultOptional();
    }
    public List<Category> findAllWithDetails() {
        return getSession()
                .createQuery("SELECT DISTINCT a FROM Category a LEFT JOIN FETCH a.publications", Category.class)
                .getResultList();
    }
}

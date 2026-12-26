package ru.habr.hibernate.example.repository;

import org.hibernate.SessionFactory;
import ru.habr.hibernate.example.entity.Author;
import ru.habr.hibernate.example.entity.Publication;

import java.util.List;
import java.util.Optional;

public class AuthorRepository extends BaseRepository<Author, Long>{
    public AuthorRepository(SessionFactory sessionFactory) {
        super(sessionFactory, Author.class);
    }
    public Optional<Author> findByNickname(String nickname) {
        return getSession()
                .createQuery("FROM Author a WHERE a.nickname = :nickname", Author.class)
                .setParameter("nickname", nickname)
                .uniqueResultOptional();
    }
    public List<Author> findAllWithDetails() {
        return getSession()
                .createQuery("SELECT DISTINCT a FROM Author a LEFT JOIN FETCH a.publications", Author.class)
                .getResultList();
    }
}

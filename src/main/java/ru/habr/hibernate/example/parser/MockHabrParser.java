package ru.habr.hibernate.example.parser;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class MockHabrParser implements HabrParser {

    private static final Logger log = LoggerFactory.getLogger("APP");

    @Override
    public List<ParsedPublicationDto> parseArticles() {
        log.info("Используется MockHabrParser: возвращаем тестовые статьи");

        return List.of(
                new ParsedPublicationDto(
                        "Тестовая статья о Hibernate",
                        LocalDateTime.now().minusHours(1),
                        7,
                        1500,
                        "Краткое превью статьи о Hibernate ORM.",
                        "https://example.com/images/hibernate.png",
                        "https://habr.com/ru/articles/100001/",
                        new ParsedPublicationDto.ParsedAuthorDto(
                                "mock_author",
                                "Иван Тестовый",
                                new BigDecimal("4.75"),
                                120
                        ),
                        List.of(
                                new ParsedPublicationDto.ParsedCategoryDto("java", "Java"),
                                new ParsedPublicationDto.ParsedCategoryDto("hibernate", "Hibernate")
                        )
                ),
                new ParsedPublicationDto(
                        "Тестовая статья о H2",
                        LocalDateTime.now().minusMinutes(30),
                        5,
                        800,
                        "Краткое превью статьи о встраиваемой СУБД H2.",
                        null,
                        "https://habr.com/ru/articles/100002/",
                        new ParsedPublicationDto.ParsedAuthorDto(
                                "mock_author",
                                "Иван Тестовый",
                                new BigDecimal("4.75"),
                                120
                        ),
                        List.of(
                                new ParsedPublicationDto.ParsedCategoryDto("java", "Java"),
                                new ParsedPublicationDto.ParsedCategoryDto("databases", "Базы данных")
                        )
                )
        );
    }
}

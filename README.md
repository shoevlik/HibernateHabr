# Лабораторная работа 5 по дисциплинам «Введение в Java-технологии» и «Тестирование ПО».

Цель проекта

Сбор статей с сайта habr.com, сохранение их в реляционную БД через Hibernate ORM и покрытие многослойной архитектуры пирамидой тестов: модульные тесты с Mockito, интеграционные тесты с H2 и тесты планировщика.

Стек и версии

- Java 21
- Maven
- Hibernate ORM 7.4.15.Final
- H2 2.5.252 (in-memory)
- Lombok 1.18.40
- Jsoup 1.24.1
- Logback 1.6.3
- JUnit 5.13.4, Mockito 5.22.0, JaCoCo 0.8.16

Покрытие

<img width="989" height="412" alt="image" src="https://github.com/user-attachments/assets/e765394b-1961-4392-a475-008958f0277f" />


Структура проекта

```text
HibernateHabr/
├── pom.xml
├── README.md
├── logs/
│   ├── app.log
│   └── normal.log
└── src/
    ├── main/
    │   ├── java/ru/habr/hibernate/example/
    │   │   ├── Main.java                    # точка входа
    │   │   ├── HabrApplication.java     # сборка зависимостей, H2 Console, shutdown hook
    │   │   ├── entity/                      # Publication, Info, Author, Category
    │   │   ├── repository/                  # BaseRepository + 3 репозитория
    │   │   ├── dto/                         # ParsedPublicationDto (record)
    │   │   ├── mapper/                      # PublicationMapper
    │   │   ├── parser/                      # HabrParser, MockHabrParser, JsoupHabrParser, HabrSettings
    │   │   ├── scheduler/                   # SyncScheduler
    │   │   └── service/                     # HabrSyncService, ArticleUpsertService
    │   └── resources/
    │       ├── hibernate.cfg.xml            # основная БД
    │       └── logback.xml
    └── test/
        ├── java/ru/habr/hibernate/example/
        │   ├── mapper/
        │   ├── service/
        │   ├── integration/
        │   ├── scheduler/
        │   └── parser/
        └── resources/
            ├── hibernate.cfg.xml            # тестовая БД
            └── html/
                ├── habr-page-1.html 
                ├── habr-page-2.html 
                └── habr-page-3.html           # сохранённые страницы для оффлайн-теста парсера

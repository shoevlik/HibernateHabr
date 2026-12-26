package ru.habr.hibernate.example;

import org.h2.tools.Server;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.parser.HabrParser;
import ru.habr.hibernate.example.parser.JsoupHabrParser;
import ru.habr.hibernate.example.parser.MockHabrParser;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;
import ru.habr.hibernate.example.service.HabrSyncService;

import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class Main {

    private static final Logger log = LoggerFactory.getLogger("APP");
    //private static final Logger errorLog = LoggerFactory.getLogger("ERROR");

    public static void main(String[] args) {
        Server webServer = null;

        // H2 Console
        try {
            webServer = Server.createWebServer(
                    "-web", "-webAllowOthers", "-webPort", "8082"
            ).start();
            log.info("H2 консоль доступна по адресу: {}", webServer.getURL());
        } catch (SQLException e) {
            log.error("Не удалось запустить H2 консоль: {}", e.getMessage(), e);
            throw new RuntimeException(e);
        }

        SessionFactory sessionFactory = null;
        ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor();

        try {
            sessionFactory = new Configuration()
                    .configure()
                    .buildSessionFactory();
            log.info("SessionFactory успешно создан");

            AuthorRepository authorRepository = new AuthorRepository(sessionFactory);
            CategoryRepository categoryRepository = new CategoryRepository(sessionFactory);
            PublicationRepository publicationRepository = new PublicationRepository(sessionFactory);
            PublicationMapper publicationMapper = new PublicationMapper();

            HabrSyncService syncService = new HabrSyncService(
                    sessionFactory,
                    authorRepository,
                    categoryRepository,
                    publicationRepository,
                    publicationMapper
            );
            HabrParser habrParser = new JsoupHabrParser();
            //HabrParser habrParser = new MockHabrParser();

            //scheduler = Executors.newSingleThreadScheduledExecutor();

            final SessionFactory finalSessionFactory = sessionFactory;
            final Server finalWebServer = webServer;

            Runnable syncTask = () -> {
                try {
                    log.info("Запуск задачи синхронизации статей");
                    List<ParsedPublicationDto> parsedArticles = habrParser.parseArticles();

                    if (!parsedArticles.isEmpty()) {
                        syncService.saveOrUpdateArticles(parsedArticles);
                        log.info("[{}] Синхронизировано статей: {}",
                                LocalDateTime.now(), parsedArticles.size());
                    } else {
                        log.info("[{}] Новых данных не получено.", LocalDateTime.now());
                    }
                } catch (Exception e) {
                    // Важно: не пробрасываем исключение, иначе планировщик остановится
                    log.error("Ошибка во время выполнения задачи по расписанию: {}",
                            e.getMessage(), e);
                }
            };

            // Задание 7: каждые 10 секунд
            scheduler.scheduleWithFixedDelay(syncTask, 0, 10, TimeUnit.SECONDS);
            log.info("Планировщик запущен: синхронизация каждые 10 секунд");

            // Graceful shutdown
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                log.info("Остановка приложения, закрытие соединений...");

                if (scheduler != null) {
                    scheduler.shutdown();
                    try {
                        if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                            scheduler.shutdownNow();
                        }
                    } catch (InterruptedException e) {
                        scheduler.shutdownNow();
                        Thread.currentThread().interrupt();
                    }
                }

                if (finalSessionFactory != null && finalSessionFactory.isOpen()) {
                    finalSessionFactory.close();
                }

                if (finalWebServer != null && finalWebServer.isRunning(false)) {
                    finalWebServer.stop();
                }

                log.info("Ресурсы успешно освобождены.");
            }));

            // Держим main-поток живым, пока приложение не остановят
            Thread.currentThread().join();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Главный поток был прерван: {}", e.getMessage(), e);
        } catch (Exception e) {
            log.error("Критическая ошибка при запуске приложения: {}", e.getMessage(), e);
            e.printStackTrace();
        }
    }
}
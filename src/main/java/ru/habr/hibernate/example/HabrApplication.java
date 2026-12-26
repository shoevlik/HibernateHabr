package ru.habr.hibernate.example;

import org.h2.tools.Server;
import org.hibernate.SessionFactory;
import org.hibernate.cfg.Configuration;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.mapper.PublicationMapper;
import ru.habr.hibernate.example.parser.HabrParser;
import ru.habr.hibernate.example.parser.JsoupHabrParser;
import ru.habr.hibernate.example.repository.AuthorRepository;
import ru.habr.hibernate.example.repository.CategoryRepository;
import ru.habr.hibernate.example.repository.PublicationRepository;
import ru.habr.hibernate.example.scheduler.SyncScheduler;
import ru.habr.hibernate.example.service.ArticleUpsertService;
import ru.habr.hibernate.example.service.HabrSyncService;

import java.sql.SQLException;

public class HabrApplication {

    private static final Logger log = LoggerFactory.getLogger(HabrApplication.class);

    private static final long SYNC_DELAY_SECONDS = 10;

    public void run() {
        Server webServer = startH2Console();
        SessionFactory sessionFactory = null;
        SyncScheduler scheduler = null;

        try {
            sessionFactory = new Configuration()
                    .configure()
                    .buildSessionFactory();
            log.info("SessionFactory успешно создан");

            AuthorRepository authorRepository = new AuthorRepository(sessionFactory);
            CategoryRepository categoryRepository = new CategoryRepository(sessionFactory);
            PublicationRepository publicationRepository = new PublicationRepository(sessionFactory);
            PublicationMapper publicationMapper = new PublicationMapper();

            ArticleUpsertService articleUpsertService = new ArticleUpsertService(
                    sessionFactory,
                    authorRepository,
                    categoryRepository,
                    publicationRepository,
                    publicationMapper
            );

            HabrSyncService syncService = new HabrSyncService(articleUpsertService);

            // Задание 8: реальный парсер (при необходимости можно подменить на MockHabrParser)
            HabrParser parser = new JsoupHabrParser();

            scheduler = SyncScheduler.createDefault(parser, syncService);
            scheduler.start(SYNC_DELAY_SECONDS);

            registerShutdownHook(sessionFactory, scheduler, webServer);

            // Держим приложение запущенным до Stop / Ctrl+C
            Thread.currentThread().join();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.error("Главный поток был прерван: {}", e.getMessage(), e);
        } catch (Exception e) {
            log.error("Критическая ошибка при запуске приложения: {}", e.getMessage(), e);
            e.printStackTrace();
        }
    }

    private Server startH2Console() {
        try {
            Server server = Server.createWebServer(
                    "-web", "-webAllowOthers", "-webPort", "8082"
            ).start();
            System.out.print(server.getURL());
            log.info("H2 консоль доступна по адресу: {}", server.getURL());
            return server;
        } catch (SQLException e) {
            log.error("Не удалось запустить H2 консоль: {}", e.getMessage(), e);
            throw new RuntimeException(e);
        }
    }

    private void registerShutdownHook(SessionFactory sessionFactory,
                                      SyncScheduler scheduler,
                                      Server webServer) {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            log.info("Остановка приложения, закрытие соединений...");

            if (scheduler != null) {
                scheduler.shutdown();
            }

            if (sessionFactory != null && sessionFactory.isOpen()) {
                sessionFactory.close();
            }

            if (webServer != null && webServer.isRunning(false)) {
                webServer.stop();
            }

            log.info("Ресурсы успешно освобождены.");
        }));
    }
}
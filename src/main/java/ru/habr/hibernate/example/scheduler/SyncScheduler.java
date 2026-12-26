package ru.habr.hibernate.example.scheduler;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.parser.HabrParser;
import ru.habr.hibernate.example.service.HabrSyncService;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(SyncScheduler.class);

    private final ScheduledExecutorService executor;
    private final HabrParser parser;
    private final HabrSyncService syncService;

    public SyncScheduler(ScheduledExecutorService executor,
                         HabrParser parser,
                         HabrSyncService syncService) {
        this.executor = executor;
        this.parser = parser;
        this.syncService = syncService;
    }

    public static SyncScheduler createDefault(HabrParser parser, HabrSyncService syncService) {
        return new SyncScheduler(Executors.newSingleThreadScheduledExecutor(), parser, syncService);
    }

    public void start(long delaySeconds) {
        Runnable task = () -> {
            try {
                log.info("Запуск задачи синхронизации статей");
                List<ParsedPublicationDto> articles = parser.parseArticles();

                if (!articles.isEmpty()) {
                    int count = syncService.saveOrUpdateArticles(articles);
                    log.info("[{}] Синхронизировано статей: {}", LocalDateTime.now(), count);
                } else {
                    log.info("[{}] Новых данных не получено.", LocalDateTime.now());
                }
            } catch (Exception e) {
                // Обязательно ловим, иначе планировщик остановится
                log.error("Ошибка во время выполнения задачи по расписанию: {}",
                        e.getMessage(), e);
            }
        };

        executor.scheduleWithFixedDelay(task, 0, delaySeconds, TimeUnit.SECONDS);
        log.info("Планировщик запущен: синхронизация каждые {} секунд", delaySeconds);
    }

    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}

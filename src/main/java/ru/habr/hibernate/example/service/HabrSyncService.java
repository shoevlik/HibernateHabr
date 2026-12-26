package ru.habr.hibernate.example.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;

import java.util.List;

public class HabrSyncService {

    private static final Logger log = LoggerFactory.getLogger(HabrSyncService.class);

    private final ArticleUpsertService articleUpsertService;

    public HabrSyncService(ArticleUpsertService articleUpsertService) {
        this.articleUpsertService = articleUpsertService;
    }

    public int saveOrUpdateArticles(List<ParsedPublicationDto> articles) {
        if (articles == null || articles.isEmpty()) {
            log.info("Список статей пуст, синхронизация не требуется.");
            return 0;
        }

        int processed = 0;
        for (ParsedPublicationDto dto : articles) {
            articleUpsertService.upsert(dto);
            processed++;
        }

        log.info("Обработано статей: {}", processed);
        return processed;
    }
}
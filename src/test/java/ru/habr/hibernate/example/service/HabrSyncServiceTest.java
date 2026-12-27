package ru.habr.hibernate.example.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import java.util.List;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class HabrSyncServiceTest {

    @Mock
    private ArticleUpsertService articleUpsertService;

    @InjectMocks
    private HabrSyncService syncService;

    @Test
    void saveOrUpdateArticles_shouldCallUpsertForEachDto() {
        ParsedPublicationDto dto1 = mock(ParsedPublicationDto.class);
        ParsedPublicationDto dto2 = mock(ParsedPublicationDto.class);

        int count = syncService.saveOrUpdateArticles(List.of(dto1, dto2));

        assertEquals(2, count);
        verify(articleUpsertService).upsert(dto1);
        verify(articleUpsertService).upsert(dto2);
        verifyNoMoreInteractions(articleUpsertService);
    }

    @Test
    void saveOrUpdateArticles_emptyList_shouldDoNothing() {
        int count = syncService.saveOrUpdateArticles(List.of());

        assertEquals(0, count);
        verifyNoInteractions(articleUpsertService);
    }
}

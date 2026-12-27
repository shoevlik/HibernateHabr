package ru.habr.hibernate.example.scheduler;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.parser.HabrParser;
import ru.habr.hibernate.example.service.HabrSyncService;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SyncSchedulerTest {

    @Mock
    private ScheduledExecutorService executor;
    @Mock
    private HabrParser parser;
    @Mock
    private HabrSyncService syncService;

    @Test
    void start_shouldScheduleTaskWithExpectedDelay() {
        SyncScheduler scheduler = new SyncScheduler(executor, parser, syncService);

        scheduler.start(10);

        verify(executor).scheduleWithFixedDelay(
                any(Runnable.class), eq(0L), eq(10L), eq(TimeUnit.SECONDS));
    }

    @Test
    void task_shouldSurviveExceptionAndRunAgain() {
        SyncScheduler scheduler = new SyncScheduler(executor, parser, syncService);
        scheduler.start(10);

        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(executor).scheduleWithFixedDelay(captor.capture(), anyLong(), anyLong(), any());

        Runnable task = captor.getValue();

        doThrow(new RuntimeException("Parser error")).when(parser).parseArticles();

        assertDoesNotThrow(task::run);

        ParsedPublicationDto dto = mock(ParsedPublicationDto.class);
        doReturn(List.of(dto))
                .when(parser).parseArticles();
        when(syncService.saveOrUpdateArticles(anyList())).thenReturn(1);

        assertDoesNotThrow(task::run);

        verify(parser, times(2)).parseArticles();
        verify(syncService, times(1)).saveOrUpdateArticles(anyList());
    }
}

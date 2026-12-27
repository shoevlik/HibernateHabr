package ru.habr.hibernate.example.parser;

import org.jsoup.Jsoup;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

class JsoupHabrParserTest {

    private String readResource(String path) throws IOException {
        try (InputStream is = getClass().getResourceAsStream(path)) {
            assertNotNull(is, "Ресурс не найден: " + path);
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private JsoupHabrParser offlineParser(String html) {
        return new JsoupHabrParser(url -> Jsoup.parse(html)) {
            @Override
            protected AuthorStats fetchAuthorStats(String nickname) {
                return new AuthorStats(new BigDecimal("4.50"), 100);
            }
        };
    }

    @Test
    void parseArticles_shouldParseFirstPageFromLocalHtmlWithoutNetwork() throws Exception {
        String html = readResource("/html/habr-page.html");
        JsoupHabrParser parser = offlineParser(html);

        List<ParsedPublicationDto> result = parser.parseArticles();

        assertFalse(result.isEmpty(), "Статьи должны быть найдены");

        ParsedPublicationDto first = result.get(0);
        assertNotNull(first.title());
        assertFalse(first.title().isBlank());
        assertTrue(first.fullTextUrl().startsWith("https://habr.com/"));
        assertNotNull(first.author());
        assertEquals(new BigDecimal("4.50"), first.author().rating());
        assertEquals(100, first.author().followersCount());
    }

    @Test
    void parseHtml_shouldParseSavedHtmlWithoutNetwork() throws Exception {
        String html = readResource("/html/habr-page.html");
        JsoupHabrParser parser = offlineParser(html);

        List<ParsedPublicationDto> result = parser.parseHtml(html);

        assertFalse(result.isEmpty());
        assertNotNull(result.get(0).publishedAt());
    }

    @Test
    void parseDocument_emptyHtml_shouldReturnEmptyList() {
        JsoupHabrParser parser = offlineParser("");
        List<ParsedPublicationDto> result = parser.parseHtml("<html><body></body></html>");

        assertTrue(result.isEmpty());
    }
}
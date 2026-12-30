package ru.habr.hibernate.example.parser;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.junit.jupiter.api.Test;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import java.io.IOException;
import java.io.InputStream;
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

    @Test
    void parseHtml_shouldExtractArticlesFromSavedPage() throws Exception {
        String html = readResource("/html/habr-page-1.html");

        JsoupHabrParser parser = new JsoupHabrParser();
        List<ParsedPublicationDto> result = parser.parseHtml(html);

        assertFalse(result.isEmpty());

        ParsedPublicationDto first = result.get(0);
        assertNotNull(first.title());
        assertFalse(first.title().isBlank());
        assertNotNull(first.fullTextUrl());
        assertTrue(first.fullTextUrl().startsWith("https://habr.com/"));
        assertNotNull(first.author());
        assertNotNull(first.author().nickname());
    }

    @Test
    void parseArticles_withLocalPageLoader_shouldNotUseNetwork() {
        PageLoader localLoader = url -> {
            String resource = url.contains("page2") ? "/html/habr-page-2.html" : "/html/habr-page-1.html";
            String html = readResource(resource);
            return Jsoup.parse(html);
        };

        HabrSettings settings = new HabrSettings(1, 2);
        JsoupHabrParser parser = new JsoupHabrParser(settings, localLoader);

        List<ParsedPublicationDto> result = parser.parseArticles();

        assertFalse(result.isEmpty());
        assertTrue(result.size() >= 2);
    }

}
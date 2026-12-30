package ru.habr.hibernate.example.parser;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import ru.habr.hibernate.example.dto.ParsedPublicationDto;
import ru.habr.hibernate.example.parser.HabrSettings;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

public class JsoupHabrParser implements HabrParser {

    private static final Logger log = LoggerFactory.getLogger(JsoupHabrParser.class);

    private static final String BASE_URL = "https://habr.com/ru/articles/";

    private final HabrSettings settings;
    private final PageLoader pageLoader;

    public JsoupHabrParser() {
        this(new HabrSettings(1, 2), JsoupHabrParser::defaultLoad);
    }

    public JsoupHabrParser(HabrSettings settings) {
        this(settings, JsoupHabrParser::defaultLoad);
    }

    public JsoupHabrParser(HabrSettings settings, PageLoader pageLoader) {
        this.settings = settings;
        this.pageLoader = pageLoader;
    }

    private static Document defaultLoad(String url) throws IOException {
        return Jsoup.connect(url)
                .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                .timeout(15_000)
                .get();
    }

    @Override
    public List<ParsedPublicationDto> parseArticles() {
        List<ParsedPublicationDto> result = new ArrayList<>();

        for (int page = settings.getStartPage(); page <= settings.getEndPage(); page++) {
            String url = settings.getPageUrl(page);
            log.info("Парсинг страницы {}: {}", page, url);

            try {
                Document document = pageLoader.load(url);
                List<ParsedPublicationDto> pageResult = parseDocument(document);
                result.addAll(pageResult);

                if (page < settings.getEndPage()) {
                    Thread.sleep(1000);
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.error("Парсинг был прерван: {}", e.getMessage(), e);
                break;
            } catch (Exception e) {
                log.error("Ошибка загрузки/парсинга страницы {} ({}): {}",
                        page, url, e.getMessage(), e);
            }
        }

        log.info("Всего собрано статей со всех страниц: {}", result.size());
        return result;
    }

    public List<ParsedPublicationDto> parseHtml(String html) {
        return parseDocument(Jsoup.parse(html));
    }

    public List<ParsedPublicationDto> parseDocument(Document document) {
        List<ParsedPublicationDto> result = new ArrayList<>();
        Elements articles = document.select("article.tm-articles-list__item");
        log.info("Найдено карточек статей на странице: {}", articles.size());

        for (Element article : articles) {
            try {
                ParsedPublicationDto dto = parseArticle(article);
                if (dto != null) {
                    result.add(dto);
                }
            } catch (Exception e) {
                log.error("Ошибка парсинга статьи: {}", e.getMessage(), e);
            }
        }
        return result;
    }

    private ParsedPublicationDto parseArticle(Element article) {
        Element titleEl = article.selectFirst("a.tm-title__link");
        if (titleEl == null) {
            log.warn("Не найден заголовок, статья пропущена");
            return null;
        }

        String title = titleEl.text().trim();
        String href = titleEl.attr("href");
        String fullTextUrl = normalizeUrl(href);

        ParsedPublicationDto.ParsedAuthorDto authorDto = parseAuthor(article);
        LocalDateTime publishedAt = parsePublishedAt(article);
        Integer readingTime = parseReadingTime(article);
        Integer viewsCount = parseViewsCount(article);

        Element previewEl = article.selectFirst(".lead");
        String previewText = previewEl != null ? previewEl.text().trim() : "";

        String imageUrl = parseImageUrl(article);
        List<ParsedPublicationDto.ParsedCategoryDto> categories = parseCategories(article);

        return new ParsedPublicationDto(
                title,
                publishedAt,
                readingTime,
                viewsCount,
                previewText,
                imageUrl,
                fullTextUrl,
                authorDto,
                categories
        );
    }

    private ParsedPublicationDto.ParsedAuthorDto parseAuthor(Element article) {
        Element authorEl = article.selectFirst("a.tm-user-info__username");
        if (authorEl == null) {
            return new ParsedPublicationDto.ParsedAuthorDto(
                    "unknown", "Неизвестно", BigDecimal.ZERO, 0
            );
        }

        String name = authorEl.text().trim();
        String href = authorEl.attr("href");
        String nickname = extractNickname(href, name);

        AuthorStats stats = fetchAuthorStats(nickname);

        return new ParsedPublicationDto.ParsedAuthorDto(
                nickname,
                name,
                stats.rating(),
                stats.followersCount()
        );
    }

    protected AuthorStats fetchAuthorStats(String nickname) {
        try {
            String url = "https://habr.com/kek/v2/users/" + nickname + "/card";
            String json = Jsoup.connect(url)
                    .userAgent("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                    .ignoreContentType(true)
                    .timeout(10_000)
                    .execute()
                    .body();

            JsonNode root = new ObjectMapper().readTree(json);

            BigDecimal rating = BigDecimal.ZERO;
            if (root.has("rating") && !root.get("rating").isNull()) {
                rating = root.get("rating").decimalValue();
            }

            int followers = 0;
            JsonNode followStats = root.get("followStats");
            if (followStats != null && followStats.has("followersCount")) {
                followers = followStats.get("followersCount").asInt();
            }

            return new AuthorStats(rating, followers);
        } catch (Exception e) {
            log.error("Не удалось получить статистику автора {}: {}", nickname, e.getMessage());
            return new AuthorStats(BigDecimal.ZERO, 0);
        }
    }

    record AuthorStats(BigDecimal rating, int followersCount) {}

    private LocalDateTime parsePublishedAt(Element article) {
        Element timeEl = article.selectFirst("time[datetime]");
        if (timeEl == null) {
            return LocalDateTime.now();
        }

        String dateStr = timeEl.attr("datetime").trim();
        try {
            return OffsetDateTime.parse(dateStr).toLocalDateTime();
        } catch (Exception ignored) {
            try {
                if (dateStr.contains(".")) {
                    dateStr = dateStr.substring(0, dateStr.indexOf('.'));
                }
                if (dateStr.contains("+")) {
                    dateStr = dateStr.substring(0, dateStr.indexOf('+'));
                }
                dateStr = dateStr.replace("Z", "");
                return LocalDateTime.parse(dateStr);
            } catch (Exception e) {
                log.error("Не удалось распарсить дату '{}': {}", dateStr, e.getMessage());
                return LocalDateTime.now();
            }
        }
    }

    private Integer parseReadingTime(Element article) {
        Element el = article.selectFirst(".tm-article-reading-time__label");
        return el == null ? null : extractFirstInteger(el.text());
    }

    private Integer parseViewsCount(Element article) {
        Element el = article.selectFirst(".tm-icon-counter__value");
        if (el == null) {
            return null;
        }

        String text = el.text().trim().toUpperCase().replace(",", ".");
        try {
            if (text.endsWith("K")) {
                double value = Double.parseDouble(text.substring(0, text.length() - 1));
                return (int) Math.round(value * 1000);
            }
            if (text.endsWith("M")) {
                double value = Double.parseDouble(text.substring(0, text.length() - 1));
                return (int) Math.round(value * 1_000_000);
            }
            return extractFirstInteger(text);
        } catch (Exception e) {
            log.debug("Не удалось распарсить просмотры '{}'", text);
            return null;
        }
    }

    private String parseImageUrl(Element article) {
        Element imgEl = article.selectFirst("img.lead-image");
        if (imgEl == null) {
            return null;
        }

        String imgUrl = imgEl.attr("data-src");
        if (imgUrl.isEmpty()) {
            imgUrl = imgEl.attr("src");
        }
        if (imgUrl.isEmpty()) {
            return null;
        }
        return normalizeUrl(imgUrl);
    }

    private List<ParsedPublicationDto.ParsedCategoryDto> parseCategories(Element article) {
        List<ParsedPublicationDto.ParsedCategoryDto> categories = new ArrayList<>();

        Elements hubs = article.select("a.tm-publication-hub__link");
        for (Element hub : hubs) {
            String title = hub.text().trim();
            if (title.isEmpty()) continue;

            String slug = extractSlug(hub.attr("href"), title);
            categories.add(new ParsedPublicationDto.ParsedCategoryDto(slug, title));
        }

        return categories;
    }

    private String normalizeUrl(String url) {
        if (url == null || url.isBlank()) {
            return "";
        }
        url = url.trim();
        if (url.startsWith("//")) {
            return "https:" + url;
        }
        if (url.startsWith("/")) {
            return "https://habr.com" + url;
        }
        if (!url.startsWith("http")) {
            return "https://habr.com/" + url;
        }
        return url;
    }

    private String extractNickname(String href, String fallback) {
        if (href == null || href.isBlank()) {
            return fallback.toLowerCase().replace(" ", "_");
        }
        String[] parts = href.split("/");
        for (int i = parts.length - 1; i >= 0; i--) {
            if (!parts[i].isBlank()) {
                return parts[i];
            }
        }
        return fallback.toLowerCase().replace(" ", "_");
    }

    private String extractSlug(String href, String fallback) {
        if (href == null || href.isBlank()) {
            return fallback.toLowerCase().replace(" ", "-");
        }
        String[] parts = href.split("/");
        for (int i = parts.length - 1; i >= 0; i--) {
            if (!parts[i].isBlank()) {
                return parts[i];
            }
        }
        return fallback.toLowerCase().replace(" ", "-");
    }

    private Integer extractFirstInteger(String text) {
        if (text == null) return null;
        StringBuilder digits = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (Character.isDigit(c)) {
                digits.append(c);
            } else if (!digits.isEmpty()) {
                break;
            }
        }
        if (digits.isEmpty()) {
            return null;
        }
        try {
            return Integer.parseInt(digits.toString());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
package ru.habr.hibernate.example.parser;

import org.jsoup.nodes.Document;
import java.io.IOException;

@FunctionalInterface
public interface PageLoader {
    Document load(String url) throws IOException;
}

package com.example.bookclub.catalog;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class OpenLibraryQueryBuilder {
    private String isbn;
    private String title;
    private String author;
    private String freeText;
    private int limit = 5;

    public OpenLibraryQueryBuilder isbn(String isbn) {
        this.isbn = isbn;
        return this;
    }

    public OpenLibraryQueryBuilder title(String title) {
        this.title = title;
        return this;
    }

    public OpenLibraryQueryBuilder author(String author) {
        this.author = author;
        return this;
    }

    public OpenLibraryQueryBuilder query(String freeText) {
        this.freeText = freeText;
        return this;
    }

    public OpenLibraryQueryBuilder limit(int limit) {
        this.limit = limit;
        return this;
    }

    public String buildQueryString() {
        List<String> parts = new ArrayList<>();
        if (isbn != null && !isbn.isBlank()) {
            parts.add("isbn:" + isbn.trim());
        }
        if (title != null && !title.isBlank()) {
            parts.add("title:" + quoteIfNeeded(title.trim()));
        }
        if (author != null && !author.isBlank()) {
            parts.add("author:" + quoteIfNeeded(author.trim()));
        }
        if (freeText != null && !freeText.isBlank()) {
            parts.add(freeText.trim());
        }
        return parts.isEmpty() ? "java" : String.join(" ", parts);
    }

    public String buildSearchUrl() {
        String encoded = URLEncoder.encode(buildQueryString(), StandardCharsets.UTF_8);
        return "https://openlibrary.org/search.json?q=" + encoded + "&limit=" + limit;
    }

    private String quoteIfNeeded(String value) {
        if (value.startsWith("\"") && value.endsWith("\"")) {
            return value;
        }
        return value.contains(" ") ? "\"" + value + "\"" : value;
    }
}
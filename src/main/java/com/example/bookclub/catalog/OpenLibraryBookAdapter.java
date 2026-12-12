package com.example.bookclub.catalog;

import com.fasterxml.jackson.databind.JsonNode;

public class OpenLibraryBookAdapter {
    // Adapter pattern: adapts Open Library search JSON node into CatalogBook
    public CatalogBook adaptDoc(JsonNode doc, String fallbackIsbn) {
        String title = doc.path("title").asText("Unknown Title");
        String author = "Unknown Author";
        if (doc.has("author_name") && doc.get("author_name").isArray() && !doc.get("author_name").isEmpty()) {
            author = doc.get("author_name").get(0).asText("Unknown Author");
        }
        int pages = doc.path("number_of_pages_median").asInt(
                doc.path("number_of_pages").asInt(0)
        );
        String isbn = fallbackIsbn;
        if ((isbn == null || isbn.isBlank()) && doc.has("isbn") && doc.get("isbn").isArray() && !doc.get("isbn").isEmpty()) {
            isbn = doc.get("isbn").get(0).asText();
        }
        return new CatalogBook(isbn == null ? "" : isbn, title, author, pages);
    }
}

package com.example.bookclub.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OpenLibraryBookAdapterTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final OpenLibraryBookAdapter adapter = new OpenLibraryBookAdapter();

    @Test
    void adaptsDocAndUsesFallbackIsbnWhenMissingInDoc() throws Exception {
        JsonNode doc = mapper.readTree("""
                {
                  "title": "Dune",
                  "author_name": ["Frank Herbert"],
                  "number_of_pages_median": 412
                }
                """);

        CatalogBook book = adapter.adaptDoc(doc, "9780441172719");
        assertEquals("9780441172719", book.isbn());
        assertEquals("Dune", book.title());
        assertEquals("Frank Herbert", book.author());
        assertEquals(412, book.pageCount());
    }

    @Test
    void appliesDefaultsWhenFieldsAreMissing() throws Exception {
        JsonNode doc = mapper.readTree("{}");

        CatalogBook book = adapter.adaptDoc(doc, null);
        assertEquals("", book.isbn());
        assertEquals("Unknown Title", book.title());
        assertEquals("Unknown Author", book.author());
        assertEquals(0, book.pageCount());
    }
}
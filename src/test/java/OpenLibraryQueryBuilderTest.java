package com.example.bookclub.catalog;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OpenLibraryQueryBuilderTest {

    @Test
    void defaultsToJavaSearchWithLimitFive() {
        String url = new OpenLibraryQueryBuilder().buildSearchUrl();
        assertEquals("https://openlibrary.org/search.json?q=java&limit=5", url);
    }

    @Test
    void combinesIsbnTitleAuthorAndQuotesMultiWordValues() {
        OpenLibraryQueryBuilder builder = new OpenLibraryQueryBuilder()
                .isbn("9780451524935")
                .title("Animal Farm")
                .author("George Orwell")
                .limit(10);

        assertEquals(
                "isbn:9780451524935 title:\"Animal Farm\" author:\"George Orwell\"",
                builder.buildQueryString()
        );
        assertTrue(builder.buildSearchUrl().startsWith("https://openlibrary.org/search.json?q="));
        assertTrue(builder.buildSearchUrl().endsWith("&limit=10"));
    }
}
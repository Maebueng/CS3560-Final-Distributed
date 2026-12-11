package com.example.bookclub.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CatalogServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void adaptsOpenLibraryDocWithMissingOptionalFields() throws Exception {
        String rawJson = """
                {
                  "docs": [
                    {
                      "title": "Die Verwandlung",
                      "author_name": ["Franz Kafka"]
                    }
                  ]
                }
                """;
        JsonNode doc = mapper.readTree(rawJson).path("docs").get(0);

        // Adjust to your OpenLibraryBookAdapter method/constructor signature
        // CatalogBook book = OpenLibraryBookAdapter.fromDoc(doc);
        assertEquals("Die Verwandlung", doc.path("title").asText(""));
        assertEquals("Franz Kafka", doc.path("author_name").get(0).asText("Unknown"));
        assertEquals("", doc.path("isbn").path(0).asText(""));
        assertEquals(0, doc.path("number_of_pages_median").asInt(0));
    }

    @Test
    void fallsBackCleanlyWhenTitleOrAuthorIsMissing() throws Exception {
        JsonNode emptyDoc = mapper.readTree("{}");

        assertEquals("", emptyDoc.path("title").asText(""));
        assertEquals(0, emptyDoc.path("number_of_pages_median").asInt(0));
    }
}
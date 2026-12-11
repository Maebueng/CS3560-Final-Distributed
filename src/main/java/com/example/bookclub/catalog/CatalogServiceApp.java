package com.example.bookclub.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.javalin.Javalin;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiConsumer;

public class CatalogServiceApp {
    public record CatalogBook(String isbn, String title, String author, int pageCount) {}

    // Adapter pattern: adapts Open Library search JSON node into CatalogBook
    public static class OpenLibraryBookAdapter {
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

    private final Map<String, CatalogBook> catalogStore = new ConcurrentHashMap<>();
    private final HttpClient httpClient;
    private final ObjectMapper mapper = new ObjectMapper();
    private final OpenLibraryBookAdapter adapter = new OpenLibraryBookAdapter();
    private final BiConsumer<String, String> eventSender; // (routingKey, jsonPayload)

    public CatalogServiceApp(HttpClient httpClient, BiConsumer<String, String> eventSender) {
        this.httpClient = httpClient;
        this.eventSender = eventSender;
    }

    public Javalin createHttpApp() {
        return Javalin.create(cfg -> {
            cfg.routes.get("/health", ctx -> ctx.json(Map.of("status", "UP", "service", "catalog-service")));
            cfg.routes.get("/catalog", ctx -> ctx.json(new ArrayList<>(catalogStore.values())));
            cfg.routes.get("/catalog/search", ctx -> {
                String q = ctx.queryParam("q");
                String isbn = ctx.queryParam("isbn");
                String query = (isbn != null && !isbn.isBlank()) ? "isbn:" + isbn.trim() : (q == null ? "java" : q.trim());

                String url = "https://openlibrary.org/search.json?q=" + URLEncoder.encode(query, StandardCharsets.UTF_8) + "&limit=5";
                HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

                JsonNode root = mapper.readTree(resp.body());
                JsonNode docs = root.path("docs");
                List<CatalogBook> results = new ArrayList<>();
                if (docs.isArray()) {
                    for (JsonNode doc : docs) {
                        CatalogBook book = adapter.adaptDoc(doc, isbn);
                        if (!book.isbn().isBlank()) {
                            catalogStore.put(book.isbn(), book);
                        }
                        results.add(book);
                        eventSender.accept("book.enriched", mapper.writeValueAsString(book));
                    }
                }
                ctx.json(results);
            });
        });
    }



    public static void main(String[] args) {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "7002"));
        new CatalogServiceApp(HttpClient.newHttpClient(), (key, payload) ->
                System.out.println("[CatalogEvent -> " + key + "] " + payload))
                .createHttpApp()
                .start(port);
    }
}
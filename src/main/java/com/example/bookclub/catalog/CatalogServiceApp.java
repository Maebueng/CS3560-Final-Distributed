package com.example.bookclub.catalog;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import io.javalin.Javalin;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeoutException;
import java.util.function.BiConsumer;

public class CatalogServiceApp {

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
                String isbn = ctx.queryParam("isbn");
                String url = new OpenLibraryQueryBuilder()
                        .isbn(isbn)
                        .title(ctx.queryParam("title"))
                        .author(ctx.queryParam("author"))
                        .query(ctx.queryParam("q"))
                        .limit(5)
                        .buildSearchUrl();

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

    public static void main(String[] args) throws IOException, TimeoutException {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "7002"));
        String host = System.getenv().getOrDefault("RABBITMQ_HOST", "localhost");
        String exchange = System.getenv().getOrDefault("RABBITMQ_EXCHANGE", "bookclub.events");

        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(host);

        Connection connection = factory.newConnection();
        Channel channel = connection.createChannel();
        channel.exchangeDeclare(exchange, "topic", true);

        BiConsumer<String, String> rabbitPublisher = (routingKey, payload) -> {
            try {
                channel.basicPublish(
                        exchange,
                        routingKey,
                        null,
                        payload.getBytes(StandardCharsets.UTF_8)
                );
                System.out.println("[CatalogEvent -> " + routingKey + "] " + payload);
            } catch (Exception e) {
                System.err.println("Failed to publish event " + routingKey + ": " + e.getMessage());
            }
        };

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                channel.close();
                connection.close();
            } catch (Exception ignored) {
            }
        }));

        new CatalogServiceApp(HttpClient.newHttpClient(), rabbitPublisher)
                .createHttpApp()
                .start(port);
    }
}

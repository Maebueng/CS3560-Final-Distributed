package com.example.bookclub.shelves;

import com.example.bookclub.shelves.model.DomainEvent;
import com.example.bookclub.shelves.model.ReviewEntry;
import com.example.bookclub.shelves.model.ShelfEntry;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import io.javalin.Javalin;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Consumer;

public class ShelvesApiApp {
    public static final String EXCHANGE_NAME = "bookclub.events";

    private final ShelfService shelfService;

    public ShelvesApiApp(Consumer<DomainEvent> publisher) {
        this.shelfService = new ShelfService(publisher, new ObjectMapper()
                .registerModule(new JavaTimeModule())
                .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS));
    }

    public Javalin createHttpApp() {
        return Javalin.create(cfg -> {
            cfg.http.defaultContentType = "application/json";

            cfg.routes.get("/health", ctx -> ctx.json(Map.of("status", "UP", "service", "shelves-api")));

            cfg.routes.get("/shelves", ctx ->
                    ctx.json(shelfService.listRanked(ctx.queryParam("sort"))));

            cfg.routes.post("/shelves", ctx -> {
                ShelfEntry created = shelfService.addOrUpdateShelf(ctx.bodyAsClass(Map.class));
                ctx.status(201).json(created);
            });

            cfg.routes.patch("/shelves/{bookId}/progress", ctx -> {
                String bookId = ctx.pathParam("bookId");
                ShelfEntry updated = shelfService.updateProgress(bookId, ctx.bodyAsClass(Map.class));
                if (updated == null) {
                    ctx.status(404).json(Map.of("error", "Book not found on shelf: " + bookId));
                    return;
                }
                ctx.json(updated);
            });

            cfg.routes.post("/reviews", ctx -> {
                ReviewEntry review = shelfService.addReview(ctx.bodyAsClass(Map.class));
                ctx.status(201).json(review);
            });

            cfg.routes.exception(IllegalArgumentException.class, (e, ctx) ->
                    ctx.status(400).json(Map.of("error", e.getMessage())));
        });
    }

    public static void main(String[] args) throws Exception {
        String host = System.getenv().getOrDefault("RABBITMQ_HOST", "localhost");
        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(host);

        Connection conn = factory.newConnection();
        Channel channel = conn.createChannel();
        channel.exchangeDeclare(EXCHANGE_NAME, "topic", true);

        Consumer<DomainEvent> rabbitPublisher = event -> {
            try {
                channel.basicPublish(
                        EXCHANGE_NAME,
                        event.eventType(),
                        null,
                        event.payloadJson().getBytes(StandardCharsets.UTF_8)
                );
            } catch (Exception e) {
                throw new RuntimeException("Failed to publish event " + event.eventType(), e);
            }
        };

        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "7001"));
        new ShelvesApiApp(rabbitPublisher).createHttpApp().start(port);
    }
}

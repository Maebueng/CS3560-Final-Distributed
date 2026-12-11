package com.example.bookclub.shelves;

import com.example.bookclub.shelves.model.DomainEvent;
import com.example.bookclub.shelves.model.ReviewEntry;
import com.example.bookclub.shelves.model.ShelfEntry;
import com.example.bookclub.shelves.patterns.*;
import com.example.bookclub.shelves.state.*;
import com.example.bookclub.shelves.validation.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.rabbitmq.client.Channel;
import com.rabbitmq.client.Connection;
import com.rabbitmq.client.ConnectionFactory;
import io.javalin.Javalin;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class ShelvesApiApp {
    public static final String EXCHANGE_NAME = "bookclub.events";

    private final Map<String, ShelfEntry> shelves = new ConcurrentHashMap<>();
    private final Map<String, List<ReviewEntry>> reviews = new ConcurrentHashMap<>();
    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private final EventFactory eventFactory = new EventFactory();
    private final Consumer<DomainEvent> publisher;

    public ShelvesApiApp(Consumer<DomainEvent> publisher) {
        this.publisher = publisher;
    }

    public Javalin createHttpApp() {
        return Javalin.create(cfg -> {
            cfg.http.defaultContentType = "application/json";

            cfg.routes.get("/health", ctx -> ctx.json(Map.of("status", "UP", "service", "shelves-api")));

            cfg.routes.get("/shelves", ctx -> {
                String sort = ctx.queryParam("sort");
                List<ShelfEntry> list = new ArrayList<>(shelves.values());
                BookRankingStrategy strategy = "progress".equalsIgnoreCase(sort)
                        ? new ByProgressStrategy()
                        : new ByRatingStrategy();
                ctx.json(strategy.rank(list));
            });

            cfg.routes.post("/shelves", ctx -> {
                Map<?, ?> body = ctx.bodyAsClass(Map.class);
                String bookId = Objects.toString(body.get("bookId"), "").trim();
                String title = Objects.toString(body.get("title"), bookId).trim();
                String rawStatus = Objects.toString(body.get("status"), "WANT_TO_READ");
                int currentPage = body.get("currentPage") instanceof Number n ? n.intValue() : 0;
                int totalPages = body.get("totalPages") instanceof Number n ? n.intValue() : 0;

                ValidationHandler<ShelfUpdatePayload> chain = new ShelfStateValidator();
                chain.linkWith(new PageProgressValidator());
                chain.validate(new ShelfUpdatePayload(rawStatus, currentPage, totalPages));

                ShelfStatusState state = new WantToReadState().transitionTo(rawStatus);
                int normalizedPage = state.normalizePageOnTransition(currentPage, totalPages);

                ShelfEntry entry = new ShelfEntry(bookId, title, state.name(), normalizedPage, totalPages, avgRating(bookId), Instant.now());
                shelves.put(bookId, entry);

                String jsonPayload = mapper.writeValueAsString(Map.of(
                        "bookId", entry.bookId(),
                        "title", entry.title(),
                        "status", entry.status(),
                        "currentPage", entry.currentPage(),
                        "totalPages", entry.totalPages()
                ));
                publisher.accept(eventFactory.shelfUpdated(bookId, jsonPayload));
                ctx.status(201).json(entry);
            });

            cfg.routes.patch("/shelves/{bookId}/progress", ctx -> {
                String bookId = ctx.pathParam("bookId");
                ShelfEntry existing = shelves.get(bookId);
                if (existing == null) {
                    ctx.status(404).json(Map.of("error", "Book not found on shelf: " + bookId));
                    return;
                }

                Map<?, ?> body = ctx.bodyAsClass(Map.class);
                String rawStatus = body.get("status") != null ? Objects.toString(body.get("status")) : existing.status();
                int currentPage = body.get("currentPage") instanceof Number n ? n.intValue() : existing.currentPage();
                int totalPages = body.get("totalPages") instanceof Number n ? n.intValue() : existing.totalPages();

                ValidationHandler<ShelfUpdatePayload> chain = new ShelfStateValidator();
                chain.linkWith(new PageProgressValidator());
                chain.validate(new ShelfUpdatePayload(rawStatus, currentPage, totalPages));

                ShelfStatusState state = new WantToReadState().transitionTo(rawStatus);
                int normalizedPage = state.normalizePageOnTransition(currentPage, totalPages);

                ShelfEntry updated = new ShelfEntry(
                        existing.bookId(), existing.title(), state.name(),
                        normalizedPage, totalPages, existing.averageRating(), Instant.now()
                );
                shelves.put(bookId, updated);

                String jsonPayload = mapper.writeValueAsString(Map.of(
                        "bookId", updated.bookId(),
                        "status", updated.status(),
                        "currentPage", updated.currentPage(),
                        "totalPages", updated.totalPages()
                ));
                publisher.accept(eventFactory.shelfUpdated(bookId, jsonPayload));
                ctx.json(updated);
            });

            cfg.routes.post("/reviews", ctx -> {
                Map<?, ?> body = ctx.bodyAsClass(Map.class);
                String bookId = Objects.toString(body.get("bookId"), "").trim();
                String reviewer = Objects.toString(body.get("reviewer"), "Reader");
                int rating = body.get("rating") instanceof Number n ? n.intValue() : -1;
                String comment = Objects.toString(body.get("comment"), "");

                new RatingRangeValidator().validate(new ReviewPayload(bookId, reviewer, rating, comment));

                ReviewEntry review = new ReviewBuilder()
                        .bookId(bookId)
                        .reviewer(reviewer)
                        .rating(rating)
                        .comment(comment)
                        .build();

                reviews.computeIfAbsent(bookId, k -> new ArrayList<>()).add(review);
                Double newAvg = avgRating(bookId);

                ShelfEntry existing = shelves.get(bookId);
                if (existing != null) {
                    shelves.put(bookId, new ShelfEntry(
                            existing.bookId(), existing.title(), existing.status(),
                            existing.currentPage(), existing.totalPages(), newAvg, Instant.now()
                    ));
                }

                String jsonPayload = mapper.writeValueAsString(Map.of(
                        "reviewId", review.reviewId(),
                        "bookId", review.bookId(),
                        "reviewer", review.reviewer(),
                        "rating", review.rating(),
                        "comment", review.comment()
                ));
                publisher.accept(eventFactory.reviewPosted(bookId, jsonPayload));
                ctx.status(201).json(review);
            });

            cfg.routes.exception(IllegalArgumentException.class, (e, ctx) ->
                    ctx.status(400).json(Map.of("error", e.getMessage())));
        });
    }

    private Double avgRating(String bookId) {
        List<ReviewEntry> list = reviews.get(bookId);
        if (list == null || list.isEmpty()) return null;
        return list.stream().mapToInt(ReviewEntry::rating).average().orElse(0.0);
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
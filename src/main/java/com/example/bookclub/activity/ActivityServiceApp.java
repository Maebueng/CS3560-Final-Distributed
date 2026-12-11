package com.example.bookclub.activity;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.rabbitmq.client.*;
import io.javalin.Javalin;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;

public class ActivityServiceApp {
    public record ActivityRecord(String eventType, String summary, Instant receivedAt) {}
    public record StatsSummary(
            int enrichedBooksCount,
            int shelfUpdatesCount,
            int reviewsPostedCount,
            int totalEvents,
            List<ActivityRecord> recentActivity
    ) {}

    private final AtomicInteger enrichedCount = new AtomicInteger();
    private final AtomicInteger shelfUpdateCount = new AtomicInteger();
    private final AtomicInteger reviewCount = new AtomicInteger();
    private final List<ActivityRecord> activityLog = new CopyOnWriteArrayList<>();
    private final ObjectMapper jsonMapper = new ObjectMapper();
    private final XmlMapper xmlMapper = new XmlMapper();

    // Observer / Consumer callback (inline parsing in v1 for later refactoring)
    public void handleEvent(String routingKey, String rawJson) {
        try {
            JsonNode node = jsonMapper.readTree(rawJson);
            switch (routingKey) {
                case "book.enriched" -> {
                    enrichedCount.incrementAndGet();
                    activityLog.add(new ActivityRecord(routingKey, "Enriched book: " + node.path("title").asText("n/a"), Instant.now()));
                }
                case "shelf.updated" -> {
                    shelfUpdateCount.incrementAndGet();
                    activityLog.add(new ActivityRecord(routingKey, "Shelf " + node.path("bookId").asText() + " -> " + node.path("status").asText(), Instant.now()));
                }
                case "review.posted" -> {
                    reviewCount.incrementAndGet();
                    activityLog.add(new ActivityRecord(routingKey, "Review rating " + node.path("rating").asInt() + "/5 for " + node.path("bookId").asText(), Instant.now()));
                }
                default -> activityLog.add(new ActivityRecord(routingKey, rawJson, Instant.now()));
            }
        } catch (Exception e) {
            activityLog.add(new ActivityRecord(routingKey, "Unparsed payload: " + rawJson, Instant.now()));
        }
    }

    public StatsSummary currentStats() {
        return new StatsSummary(
                enrichedCount.get(),
                shelfUpdateCount.get(),
                reviewCount.get(),
                activityLog.size(),
                List.copyOf(activityLog)
        );
    }

    public Javalin createHttpApp() {
        return Javalin.create(cfg -> {
            cfg.routes.get("/health", ctx -> ctx.json(Map.of("status", "UP", "service", "activity-service")));
            cfg.routes.get("/stats", ctx -> {
                StatsSummary summary = currentStats();
                String format = Optional.ofNullable(ctx.queryParam("format")).orElse("");
                String accept = Optional.ofNullable(ctx.header("Accept")).orElse("");
                if ("xml".equalsIgnoreCase(format) || accept.contains("xml")) {
                    ctx.contentType("application/xml").result(xmlMapper.writeValueAsString(summary));
                } else {
                    ctx.json(summary);
                }
            });
        });
    }



    public static void main(String[] args) throws Exception {
        String host = System.getenv().getOrDefault("RABBITMQ_HOST", "localhost");
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "7003"));

        ActivityServiceApp service = new ActivityServiceApp();
        service.createHttpApp().start(port);

        ConnectionFactory factory = new ConnectionFactory();
        factory.setHost(host);
        Connection conn = factory.newConnection();
        Channel channel = conn.createChannel();
        channel.exchangeDeclare("bookclub.events", "topic", true);
        String queue = channel.queueDeclare().getQueue();
        channel.queueBind(queue, "bookclub.events", "#");

        DeliverCallback callback = (consumerTag, delivery) -> {
            String key = delivery.getEnvelope().getRoutingKey();
            String body = new String(delivery.getBody(), StandardCharsets.UTF_8);
            service.handleEvent(key, body);
        };
        channel.basicConsume(queue, true, callback, tag -> {});
    }
}
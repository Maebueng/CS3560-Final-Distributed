package com.example.bookclub.shelves;

import com.example.bookclub.shelves.model.DomainEvent;
import com.example.bookclub.shelves.model.ReviewEntry;
import com.example.bookclub.shelves.model.ShelfEntry;
import com.example.bookclub.shelves.patterns.BookRankingStrategy;
import com.example.bookclub.shelves.patterns.ByProgressStrategy;
import com.example.bookclub.shelves.patterns.ByRatingStrategy;
import com.example.bookclub.shelves.patterns.EventFactory;
import com.example.bookclub.shelves.patterns.ReviewBuilder;
import com.example.bookclub.shelves.state.ShelfStatusState;
import com.example.bookclub.shelves.state.WantToReadState;
import com.example.bookclub.shelves.validation.PageProgressValidator;
import com.example.bookclub.shelves.validation.RatingRangeValidator;
import com.example.bookclub.shelves.validation.ReviewPayload;
import com.example.bookclub.shelves.validation.ShelfStateValidator;
import com.example.bookclub.shelves.validation.ShelfUpdatePayload;
import com.example.bookclub.shelves.validation.ValidationHandler;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public class ShelfService {
    private final Map<String, ShelfEntry> shelves = new ConcurrentHashMap<>();
    private final Map<String, List<ReviewEntry>> reviews = new ConcurrentHashMap<>();
    private final EventFactory eventFactory = new EventFactory();
    private final Consumer<DomainEvent> publisher;
    private final ObjectMapper mapper;

    public ShelfService(Consumer<DomainEvent> publisher, ObjectMapper mapper) {
        this.publisher = publisher;
        this.mapper = mapper;
    }

    public List<ShelfEntry> listRanked(String sort) {
        BookRankingStrategy strategy = "progress".equalsIgnoreCase(sort)
                ? new ByProgressStrategy()
                : new ByRatingStrategy();
        return strategy.rank(new ArrayList<>(shelves.values()));
    }

    public ShelfEntry addOrUpdateShelf(Map<?, ?> body) throws Exception {
        String bookId = Objects.toString(body.get("bookId"), "").trim();
        String title = Objects.toString(body.get("title"), bookId).trim();
        String rawStatus = Objects.toString(body.get("status"), "WANT_TO_READ");
        int currentPage = body.get("currentPage") instanceof Number n ? n.intValue() : 0;
        int totalPages = body.get("totalPages") instanceof Number n ? n.intValue() : 0;

        ShelfEntry entry = buildShelfEntry(bookId, title, rawStatus, currentPage, totalPages, avgRating(bookId));
        shelves.put(bookId, entry);
        publishShelfUpdated(bookId, entry.title(), entry.status(), entry.currentPage(), entry.totalPages(), true);
        return entry;
    }

    public ShelfEntry updateProgress(String bookId, Map<?, ?> body) throws Exception {
        ShelfEntry existing = shelves.get(bookId);
        if (existing == null) {
            return null;
        }

        String rawStatus = body.get("status") != null ? Objects.toString(body.get("status")) : existing.status();
        int currentPage = body.get("currentPage") instanceof Number n ? n.intValue() : existing.currentPage();
        int totalPages = body.get("totalPages") instanceof Number n ? n.intValue() : existing.totalPages();

        ShelfEntry updated = buildShelfEntry(existing.bookId(), existing.title(), rawStatus, currentPage, totalPages, existing.averageRating());
        shelves.put(bookId, updated);
        publishShelfUpdated(bookId, updated.title(), updated.status(), updated.currentPage(), updated.totalPages(), false);
        return updated;
    }

    public ReviewEntry addReview(Map<?, ?> body) throws Exception {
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
        return review;
    }

    private ShelfEntry buildShelfEntry(String bookId, String title, String rawStatus,
                                       int currentPage, int totalPages, Double averageRating) {
        ValidationHandler<ShelfUpdatePayload> chain = new ShelfStateValidator();
        chain.linkWith(new PageProgressValidator());
        chain.validate(new ShelfUpdatePayload(rawStatus, currentPage, totalPages));

        ShelfStatusState state = new WantToReadState().transitionTo(rawStatus);
        int normalizedPage = state.normalizePageOnTransition(currentPage, totalPages);
        return new ShelfEntry(bookId, title, state.name(), normalizedPage, totalPages, averageRating, Instant.now());
    }

    private void publishShelfUpdated(String bookId, String title, String status,
                                     int currentPage, int totalPages, boolean includeTitle) throws Exception {
        Map<String, Object> payloadMap = new LinkedHashMap<>();
        payloadMap.put("bookId", bookId);
        if (includeTitle) {
            payloadMap.put("title", title);
        }
        payloadMap.put("status", status);
        payloadMap.put("currentPage", currentPage);
        payloadMap.put("totalPages", totalPages);
        publisher.accept(eventFactory.shelfUpdated(bookId, mapper.writeValueAsString(payloadMap)));
    }

    private Double avgRating(String bookId) {
        List<ReviewEntry> list = reviews.get(bookId);
        if (list == null || list.isEmpty()) return null;
        return list.stream().mapToInt(ReviewEntry::rating).average().orElse(0.0);
    }
}
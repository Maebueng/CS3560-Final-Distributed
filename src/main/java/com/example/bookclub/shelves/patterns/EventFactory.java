package com.example.bookclub.shelves.patterns;

import com.example.bookclub.shelves.model.DomainEvent;

import java.time.Instant;

public class EventFactory {
    public DomainEvent shelfUpdated(String bookId, String payloadJson) {
        return new DomainEvent("shelf.updated", bookId, Instant.now(), payloadJson);
    }

    public DomainEvent reviewPosted(String bookId, String payloadJson) {
        return new DomainEvent("review.posted", bookId, Instant.now(), payloadJson);
    }

    public DomainEvent bookEnriched(String isbn, String payloadJson) {
        return new DomainEvent("book.enriched", isbn, Instant.now(), payloadJson);
    }
}

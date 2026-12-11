package com.example.bookclub.shelves.patterns;

import com.example.bookclub.shelves.model.ReviewEntry;

import java.time.Instant;
import java.util.UUID;

public class ReviewBuilder {
    private String bookId;
    private String reviewer = "Anonymous";
    private int rating = 5;
    private String comment = "";

    public ReviewBuilder bookId(String bookId) { this.bookId = bookId; return this; }
    public ReviewBuilder reviewer(String reviewer) { this.reviewer = reviewer; return this; }
    public ReviewBuilder rating(int rating) { this.rating = rating; return this; }
    public ReviewBuilder comment(String comment) { this.comment = comment; return this; }

    public ReviewEntry build() {
        return new ReviewEntry(
                "rev-" + UUID.randomUUID().toString().substring(0, 8),
                bookId,
                reviewer,
                rating,
                comment,
                Instant.now()
        );
    }
}

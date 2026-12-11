package com.example.bookclub.shelves.model;

import java.time.Instant;

public record ReviewEntry(
        String reviewId,
        String bookId,
        String reviewer,
        int rating,
        String comment,
        Instant createdAt
) {}

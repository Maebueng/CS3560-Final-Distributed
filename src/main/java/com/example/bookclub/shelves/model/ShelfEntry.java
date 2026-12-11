package com.example.bookclub.shelves.model;

import java.time.Instant;

public record ShelfEntry(
        String bookId,
        String title,
        String status,
        int currentPage,
        int totalPages,
        Double averageRating,
        Instant updatedAt
) {
    public double progressPercent() {
        if (totalPages <= 0) return 0.0;
        return Math.min(100.0, (currentPage * 100.0) / totalPages);
    }
}

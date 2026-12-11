package com.example.bookclub.shelves.patterns;

import com.example.bookclub.shelves.model.DomainEvent;
import com.example.bookclub.shelves.model.ReviewEntry;
import com.example.bookclub.shelves.model.ShelfEntry;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

public class ByRatingStrategy implements BookRankingStrategy {
    @Override
    public List<ShelfEntry> rank(List<ShelfEntry> entries) {
        return entries.stream()
                .sorted(Comparator.comparing(
                        (ShelfEntry e) -> e.averageRating() == null ? -1.0 : e.averageRating(),
                        Comparator.reverseOrder()
                ).thenComparing(ShelfEntry::title))
                .toList();
    }
}


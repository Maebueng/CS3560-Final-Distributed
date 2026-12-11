package com.example.bookclub.shelves.patterns;

import com.example.bookclub.shelves.model.ShelfEntry;

import java.util.Comparator;
import java.util.List;

public class ByProgressStrategy implements BookRankingStrategy {
    @Override
    public List<ShelfEntry> rank(List<ShelfEntry> entries) {
        return entries.stream()
                .sorted(Comparator.comparingDouble(ShelfEntry::progressPercent).reversed()
                        .thenComparing(ShelfEntry::title))
                .toList();
    }
}

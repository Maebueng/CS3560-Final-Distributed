package com.example.bookclub.shelves.patterns;

import com.example.bookclub.shelves.model.ShelfEntry;

import java.util.List;

public interface BookRankingStrategy {
    List<ShelfEntry> rank(List<ShelfEntry> entries);
}

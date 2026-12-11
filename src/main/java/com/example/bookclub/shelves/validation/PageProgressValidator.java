package com.example.bookclub.shelves.validation;

public class PageProgressValidator extends ValidationHandler<ShelfUpdatePayload> {
    @Override
    protected void check(ShelfUpdatePayload input) {
        int page = input.currentPage() == null ? 0 : input.currentPage();
        int total = input.totalPages() == null ? 0 : input.totalPages();
        if (page < 0) {
            throw new IllegalArgumentException("currentPage cannot be negative");
        }
        if (total > 0 && page > total) {
            throw new IllegalArgumentException("currentPage (" + page + ") exceeds totalPages (" + total + ")");
        }
    }
}

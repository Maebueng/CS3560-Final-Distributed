package com.example.bookclub.shelves.validation;

public class RatingRangeValidator extends ValidationHandler<ReviewPayload> {
    @Override
    protected void check(ReviewPayload input) {
        if (input.bookId() == null || input.bookId().isBlank()) {
            throw new IllegalArgumentException("bookId is required");
        }
        if (input.rating() < 1 || input.rating() > 5) {
            throw new IllegalArgumentException("rating must be between 1 and 5");
        }
    }
}

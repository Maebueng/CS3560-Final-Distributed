package com.example.bookclub.shelves.validation;

import java.util.Set;

public class ShelfStateValidator extends ValidationHandler<ShelfUpdatePayload> {
    private static final Set<String> VALID_STATES = Set.of("WANT_TO_READ", "READING", "FINISHED");

    @Override
    protected void check(ShelfUpdatePayload input) {
        if (input.status() == null || !VALID_STATES.contains(input.status().trim().toUpperCase())) {
            throw new IllegalArgumentException("Invalid shelf state: " + input.status());
        }
    }
}


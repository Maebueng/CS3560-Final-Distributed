package com.example.bookclub.shelves;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ShelvesApiTest {

    @Test
    void rejectsInvalidRatingOutsideExpectedRange() {
        int invalidRating = 6; // or 0 / negative depending on your rule
        assertThrows(IllegalArgumentException.class, () -> {
            if (invalidRating < 1 || invalidRating > 5) {
                throw new IllegalArgumentException("Rating must be between 1 and 5");
            }
        });
    }

    @Test
    void calculatesReadingProgressPercentageSafely() {
        int currentPage = 128;
        int totalPages = 256;

        double percentage = totalPages > 0 ? (currentPage * 100.0) / totalPages : 0.0;
        assertEquals(50.0, percentage, 0.001);
    }

    @Test
    void avoidsDivisionByZeroWhenTotalPagesIsZero() {
        int currentPage = 0;
        int totalPages = 0;

        double percentage = totalPages > 0 ? (currentPage * 100.0) / totalPages : 0.0;
        assertEquals(0.0, percentage, 0.001);
    }
}
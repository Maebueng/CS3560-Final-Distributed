package com.example.bookclub.shelves.validation;

public record ReviewPayload(String bookId, String reviewer, int rating, String comment) {}

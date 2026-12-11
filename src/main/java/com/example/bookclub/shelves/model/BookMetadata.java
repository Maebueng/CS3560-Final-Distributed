package com.example.bookclub.shelves.model;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;

public record BookMetadata(String isbn, String title, String author, int pageCount) {}


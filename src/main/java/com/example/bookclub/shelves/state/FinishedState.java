package com.example.bookclub.shelves.state;


public final class FinishedState implements ShelfStatusState {
    @Override public String name() { return "FINISHED"; }

    @Override
    public ShelfStatusState transitionTo(String targetStatus) {
        return switch (targetStatus.toUpperCase()) {
            case "FINISHED" -> this;
            case "READING" -> new ReadingState();
            case "WANT_TO_READ" -> new WantToReadState();
            default -> throw new IllegalArgumentException("Unknown shelf state: " + targetStatus);
        };
    }

    @Override
    public int normalizePageOnTransition(int currentPage, int totalPages) {
        return totalPages > 0 ? totalPages : currentPage;
    }
}
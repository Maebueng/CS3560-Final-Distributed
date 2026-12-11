package com.example.bookclub.shelves.state;


public final class ReadingState implements ShelfStatusState {
    @Override public String name() { return "READING"; }

    @Override
    public ShelfStatusState transitionTo(String targetStatus) {
        return switch (targetStatus.toUpperCase()) {
            case "READING" -> this;
            case "FINISHED" -> new FinishedState();
            case "WANT_TO_READ" -> new WantToReadState();
            default -> throw new IllegalArgumentException("Unknown shelf state: " + targetStatus);
        };
    }

    @Override
    public int normalizePageOnTransition(int currentPage, int totalPages) {
        return Math.max(1, currentPage);
    }
}
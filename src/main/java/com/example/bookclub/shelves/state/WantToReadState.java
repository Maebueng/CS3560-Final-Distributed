package com.example.bookclub.shelves.state;

public final class WantToReadState implements ShelfStatusState {
    @Override public String name() { return "WANT_TO_READ"; }

    @Override
    public ShelfStatusState transitionTo(String targetStatus) {
        return switch (targetStatus.toUpperCase()) {
            case "WANT_TO_READ" -> this;
            case "READING" -> new ReadingState();
            case "FINISHED" -> new FinishedState();
            default -> throw new IllegalArgumentException("Unknown shelf state: " + targetStatus);
        };
    }

    @Override
    public int normalizePageOnTransition(int currentPage, int totalPages) {
        return 0;
    }
}



